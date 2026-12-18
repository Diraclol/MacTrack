package com.dirac.mactrack.data.off

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

data class OffServing(
    val unitLabel: String,
    val grams: Double,
    val defaultAmount: Double,
    val hasDeclaredServing: Boolean
)

/**
 * Interprets Open Food Facts `serving_quantity`, `serving_quantity_unit`, and `serving_size`
 * into a reliable serving weight in grams, or a clearly labelled 100 g weight-based fallback
 * when serving data is missing, unparseable, out of bounds, or internally inconsistent.
 */
object OffServingParser {
    private val parenWeightRegex = Regex("""\(\s*(\d+(?:[.,]\d+)?)\s*(g|gr|grams?|ml|oz|kg)\s*\)""", RegexOption.IGNORE_CASE)
    private val anyWeightRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(g|gr|grams?|ml|oz|kg)\b""", RegexOption.IGNORE_CASE)

    fun parse(product: JSONObject): OffServing = parse(
        servingQuantity = product.optDouble("serving_quantity", Double.NaN),
        servingQuantityUnit = product.optString("serving_quantity_unit", ""),
        servingSize = product.optString("serving_size", "")
    )

    fun parse(
        servingQuantity: Double,
        servingQuantityUnit: String,
        servingSize: String
    ): OffServing {
        val qtyGrams = convertToGrams(servingQuantity, servingQuantityUnit)
        val sizeGrams = parseServingSizeGrams(servingSize)

        val resolvedGrams = when {
            qtyGrams != null && sizeGrams != null -> {
                // Allow small conversion/label rounding and use the displayed size in that case.
                if (abs(qtyGrams - sizeGrams) > sizeGrams * 0.01) null else sizeGrams
            }
            qtyGrams != null -> qtyGrams
            sizeGrams != null -> sizeGrams
            else -> null
        }?.takeIf { it.isFinite() && it in 0.5..2500.0 }

        if (resolvedGrams == null) {
            return OffServing(
                unitLabel = "g",
                grams = 100.0,
                defaultAmount = 100.0,
                hasDeclaredServing = false
            )
        }

        val cleanSize = servingSize.trim().replace(Regex("\\s+"), " ").take(40)
        val formattedGrams = if (resolvedGrams == resolvedGrams.roundToInt().toDouble()) {
            "${resolvedGrams.roundToInt()} g"
        } else {
            "${"%.1f".format(resolvedGrams)} g"
        }
        val label = if (cleanSize.isNotBlank() && !cleanSize.equals(formattedGrams, ignoreCase = true) &&
            !cleanSize.equals(formattedGrams.replace(" ", ""), ignoreCase = true)
        ) {
            "serving ($cleanSize)"
        } else {
            "serving ($formattedGrams)"
        }

        return OffServing(
            unitLabel = label,
            grams = resolvedGrams,
            defaultAmount = 1.0,
            hasDeclaredServing = true
        )
    }

    private fun convertToGrams(value: Double, unit: String): Double? {
        if (!value.isFinite() || value <= 0.0) return null
        return when (unit.trim().lowercase()) {
            "", "g", "gr", "gram", "grams", "ml" -> value
            "oz" -> value * 28.3495
            "kg", "l" -> value * 1000.0
            else -> null
        }
    }

    private fun parseServingSizeGrams(servingSize: String): Double? {
        if (servingSize.isBlank()) return null
        val match = parenWeightRegex.find(servingSize) ?: anyWeightRegex.findAll(servingSize).lastOrNull() ?: return null
        val rawNum = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val unit = match.groupValues[2]
        return convertToGrams(rawNum, unit)
    }
}
