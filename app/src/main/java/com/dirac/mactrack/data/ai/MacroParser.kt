package com.dirac.mactrack.data.ai

// Best-effort extraction of a nutrition estimate from an assistant reply, so a "Log this" action can
// prefill a review form. The model almost always lists one macro per line ("* **Protein:** 12 g"), so
// this reads labelled values line by line, using range midpoints for review. Imperfect by design -- the
// review dialog lets the user correct anything before it's logged.
object MacroParser {

    data class Estimate(
        val calories: Double,
        val protein: Double,
        val carb: Double,
        val fat: Double,
        val originalRanges: List<String> = emptyList()
    ) : java.io.Serializable {
        val hasAny: Boolean get() = calories > 0.0 || protein > 0.0 || carb > 0.0 || fat > 0.0
    }

    private val NUMBER = Regex("(\\d+(?:\\.\\d+)?)")
    private val LABEL = Regex("calories?|kcal|protein|carbohydrates?|carbs?|(?:total\\s+)?fat")
    private val RANGE_END = Regex("^\\s*(?:[-–—]|to)\\s*(\\d+(?:\\.\\d+)?)\\b")

    fun parse(text: String): Estimate {
        var cal = 0.0; var p = 0.0; var c = 0.0; var f = 0.0
        val seen = mutableSetOf<String>()
        val ranges = mutableListOf<String>()
        text.lineSequence().forEach { raw ->
            val line = raw.lowercase().replace("**", "").replace("__", "")
            if (line.contains("saturated")) return@forEach
            val label = LABEL.find(line) ?: return@forEach
            val key = when {
                label.value.startsWith("cal") || label.value == "kcal" -> "Calories"
                label.value == "protein" -> "Protein"
                label.value.startsWith("carb") -> "Carbs"
                else -> "Fat"
            }
            if (key in seen) return@forEach
            val valueText = line.substring(label.range.last + 1)
            val first = NUMBER.find(valueText) ?: return@forEach
            // Only accept punctuation/approximation between the label and value, not prose
            // such as "calories for 417 g" or an unrelated numbered ingredient.
            if (!valueText.substring(0, first.range.first).matches(Regex("[\\s:|~≈*=]*"))) return@forEach
            val low = first.value.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return@forEach
            val end = RANGE_END.find(valueText.substring(first.range.last + 1))
            val high = end?.groupValues?.get(1)?.toDoubleOrNull()
            if (end != null && (high == null || !high.isFinite() || high < low)) return@forEach
            val num = if (high != null) low + (high - low) / 2 else low
            seen += key
            if (high != null) ranges += "$key: ${first.value}${end!!.value}" + if (key == "Calories") " kcal" else " g"
            when (key) {
                "Calories" -> cal = num
                "Protein" -> p = num
                "Carbs" -> c = num
                "Fat" -> f = num
            }
        }
        // If the model gave macros but no explicit calorie line, derive it (4/4/9).
        if ("Calories" !in seen && (p > 0.0 || c > 0.0 || f > 0.0)) cal = p * 4 + c * 4 + f * 9
        return Estimate(cal, p, c, f, ranges)
    }
}
