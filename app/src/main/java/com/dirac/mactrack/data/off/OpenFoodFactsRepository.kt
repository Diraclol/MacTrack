package com.dirac.mactrack.data.off

import com.dirac.mactrack.data.network.RequestPacer
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import com.dirac.mactrack.data.food.labelNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// A lightweight branded product from an Open Food Facts NAME search: enough to render a search row and
// then open the full detail (by barcode) the same way a barcode scan does.
data class OffProduct(
    val code: String,
    val name: String,
    val kcalPer100: Double,
    val proteinPer100: Double,
    val carbPer100: Double,
    val fatPer100: Double,
    val defaultServingLabel: String = "g",
    val defaultAmount: Double = 100.0,
    val defaultGrams: Double = 100.0,
    val hasDeclaredServing: Boolean = false,
    val hasCalories: Boolean = true   // false when Open Food Facts lists none, so kcalPer100 is not a real 0
)

// The portions the full product will offer when opened, with the macros a search hit carries.
fun OffProduct.asFoodDetail(): FoodDetail {
    val perGram = Nutrients.ZERO.copy(
        kcal = kcalPer100, protein = proteinPer100, carb = carbPer100, fat = fatPer100
    ) * (1.0 / 100.0)
    val serving = OffServing(defaultServingLabel, defaultGrams, defaultAmount, hasDeclaredServing)
    return FoodDetail(name, offUnits(perGram, serving), defaultServingLabel, defaultAmount)
}

private fun offUnits(perGram: Nutrients, serving: OffServing): List<PortionUnit> = buildList {
    if (serving.hasDeclaredServing) {
        add(PortionUnit(serving.unitLabel, perGram * serving.grams, serving.grams))
    }
    add(PortionUnit("g", perGram, 1.0))
    add(PortionUnit("oz", perGram * 28.3495, 28.3495))
}

// What a barcode lookup found. NotFound means Open Food Facts answered that it has no such product.
// Unavailable means there was no usable answer, so the product may well exist.
sealed interface OffLookup {
    data class Found(val food: FoodDetail) : OffLookup
    data object NotFound : OffLookup
    data object Unavailable : OffLookup
}

internal enum class OffAnswer { Product, Unknown, Failed }

// An unknown but valid barcode comes back as HTTP 404. A malformed one is a 200 with status 0.
// Anything else (rate limit, server error, a body without a status) says nothing about the product.
internal fun offAnswer(httpCode: Int, status: Int?): OffAnswer = when {
    httpCode == 404 || (httpCode == 200 && status == 0) -> OffAnswer.Unknown
    httpCode == 200 && status == 1 -> OffAnswer.Product
    else -> OffAnswer.Failed
}

// body is only read for a 200.
internal class HttpReply(val code: Int, val body: String?)

private fun httpGet(url: String, readTimeoutMillis: Int): HttpReply {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.requestMethod = "GET"
        conn.connectTimeout = 8000
        conn.readTimeout = readTimeoutMillis
        conn.setRequestProperty("User-Agent", "MacTrack/0.1 (Android)")
        val code = conn.responseCode
        return HttpReply(code, if (code == 200) conn.inputStream.bufferedReader().use { it.readText() } else null)
    } finally {
        conn.disconnect()
    }
}

// Looks up foods in Open Food Facts -- the "branded" food source. Online-only.
// No new dependency: JVM HttpURLConnection + Android's org.json. Tests replace `get`.
class OpenFoodFactsRepository internal constructor(
    private val get: (url: String, readTimeoutMillis: Int) -> HttpReply
) {
    constructor() : this(::httpGet)

    // OFF currently allows 10 searches/minute and 15 product reads/minute per IP. Leave a small
    // margin at minute boundaries. The application shares this repository across search, scan and AI.
    private val searchPacer = RequestPacer(intervalMillis = 6_100)
    private val productPacer = RequestPacer(intervalMillis = 4_100)

    suspend fun lookup(barcode: String): OffLookup = withContext(Dispatchers.IO) {
        val digits = barcode.filter { it.isDigit() }
        if (digits.isEmpty()) return@withContext OffLookup.NotFound
        productPacer.awaitTurn()
        try {
            val reply = get("https://world.openfoodfacts.org/api/v2/product/$digits.json", 8000)
            val json = reply.body?.let(::JSONObject)
            when (offAnswer(reply.code, json?.optInt("status", -1))) {
                OffAnswer.Product -> json?.optJSONObject("product")
                    ?.let { OffLookup.Found(toFoodDetail(barcode, it)) }
                    ?: OffLookup.Unavailable
                OffAnswer.Unknown -> OffLookup.NotFound
                OffAnswer.Failed -> OffLookup.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            OffLookup.Unavailable // No connection, a timeout, or a body that isn't JSON.
        }
    }

    // Search Open Food Facts by NAME (so branded/day-to-day items appear when typed, not only by
    // barcode). Returns [] on no network / error / a too-short query, so search stays offline-safe.
    // Each hit opens via the same "branded" barcode path as a scan.
    suspend fun searchByName(query: String, limit: Int = 20): List<OffProduct> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 3) return@withContext emptyList()
        searchPacer.awaitTurn()
        val json = fetchSearch(q, limit) ?: return@withContext emptyList()
        val arr = json.optJSONArray("products") ?: return@withContext emptyList()
        val out = mutableListOf<OffProduct>()
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val code = p.optString("code").filter { it.isDigit() }
            if (code.isEmpty()) continue
            val base = p.optString("product_name").ifBlank { p.optString("product_name_en") }
            if (base.isBlank()) continue
            val brand = p.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
            val name = if (brand.isNotBlank()) "$base ($brand)" else base
            val n = p.optJSONObject("nutriments")
            val serving = OffServingParser.parse(p)
            out.add(
                OffProduct(
                    code = code,
                    name = name,
                    kcalPer100 = n?.optDouble("energy-kcal_100g", 0.0) ?: 0.0,
                    proteinPer100 = n?.optDouble("proteins_100g", 0.0) ?: 0.0,
                    carbPer100 = n?.optDouble("carbohydrates_100g", 0.0) ?: 0.0,
                    fatPer100 = n?.optDouble("fat_100g", 0.0) ?: 0.0,
                    defaultServingLabel = serving.unitLabel,
                    defaultAmount = serving.defaultAmount,
                    defaultGrams = serving.grams,
                    hasDeclaredServing = serving.hasDeclaredServing,
                    hasCalories = n?.numberOrNull("energy-kcal_100g") != null
                )
            )
        }
        out
    }

    private fun fetchSearch(query: String, limit: Int): JSONObject? = try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        get(
            "https://world.openfoodfacts.org/cgi/search.pl?search_terms=$encoded" +
                "&search_simple=1&action=process&json=1&page_size=$limit" +
                "&fields=code,product_name,product_name_en,brands,nutriments,serving_size,serving_quantity,serving_quantity_unit",
            10_000
        ).body?.let(::JSONObject)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun toFoodDetail(barcode: String, product: JSONObject): FoodDetail {
        val n = product.optJSONObject("nutriments") ?: JSONObject()
        // Per-100g values. Macros/fiber/sugar/satfat are grams; OFF sodium_100g is grams -> mg.
        // OFF's potassium/cholesterol coverage and units are inconsistent, so leave them 0 for
        // now rather than risk order-of-magnitude errors.
        val per100 = Nutrients(
            kcal = n.optDouble("energy-kcal_100g", 0.0),
            protein = n.optDouble("proteins_100g", 0.0),
            carb = n.optDouble("carbohydrates_100g", 0.0),
            fat = n.optDouble("fat_100g", 0.0),
            fiber = n.optDouble("fiber_100g", 0.0),
            sugar = n.optDouble("sugars_100g", 0.0),
            satFat = n.optDouble("saturated-fat_100g", 0.0),
            sodium = n.optDouble("sodium_100g", 0.0) * 1000.0,
            potassium = 0.0,
            cholesterol = 0.0
        )
        val perGram = per100 * (1.0 / 100.0)

        val brand = product.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
        val baseName = product.optString("product_name").ifBlank {
            product.optString("product_name_en").ifBlank { "Barcode $barcode" }
        }
        val name = if (brand.isNotBlank()) "$baseName ($brand)" else baseName

        val serving = OffServingParser.parse(product)
        return FoodDetail(
            name = name,
            units = offUnits(perGram, serving),
            defaultUnitLabel = serving.unitLabel,
            defaultAmount = serving.defaultAmount,
            labelNote = labelNote(
                kcal = n.numberOrNull("energy-kcal_100g"),
                protein = n.numberOrNull("proteins_100g"),
                carb = n.numberOrNull("carbohydrates_100g"),
                fat = n.numberOrNull("fat_100g"),
                fiber = n.numberOrNull("fiber_100g"),
                alcoholic = isAlcoholic(product, n)
            )
        )
    }

    // Tells a missing value apart from a listed 0.
    private fun JSONObject.numberOrNull(key: String): Double? =
        optDouble(key, Double.NaN).takeIf { it.isFinite() && it >= 0.0 }

    private fun isAlcoholic(product: JSONObject, nutriments: JSONObject): Boolean {
        if ((nutriments.numberOrNull("alcohol_100g") ?: 0.0) > 0.0) return true
        val tags = product.optJSONArray("categories_tags") ?: return false
        return (0 until tags.length()).any { tags.optString(it) == "en:alcoholic-beverages" }
    }
}
