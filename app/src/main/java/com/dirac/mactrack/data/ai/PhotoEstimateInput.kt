package com.dirac.mactrack.data.ai

import java.math.BigDecimal

// Blank weight is optional. Both dot and comma decimal keyboards are accepted; no grouping marks.
object PhotoEstimateInput {
    fun grams(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it.isFinite() && it > 0.0 }

    fun validWeight(text: String): Boolean = text.isBlank() || grams(text) != null

    fun prompt(description: String, weight: String): String {
        require(validWeight(weight)) { "Enter a positive food weight in grams." }
        val question = description.trim().ifEmpty { "Estimate the calories and macros of this food." }
        val grams = grams(weight) ?: return question
        val amount = BigDecimal.valueOf(grams).stripTrailingZeros().toPlainString()
        return "$question\n\nThe food shown weighs $amount g, excluding the container. " +
            "Estimate calories and macros for that total food weight. State assumptions and uncertainty."
    }
}
