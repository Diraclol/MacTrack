package com.dirac.mactrack.data.food

// Something worth checking on the package before trusting an Open Food Facts entry. Not a quality score.
enum class LabelNote { CaloriesDisagree, NoCalories }

/**
 * Compares the stated calories with the macros, all per 100 g. null means the source doesn't list it.
 *
 * Fibre may supply 0 to 6 kcal/g. Labels differ on whether carbs already include fibre and Open Food
 * Facts doesn't say which, so the lowest estimate takes fibre out of the carbs and the highest adds
 * it on top. Only a gap over both 20 kcal and 20% of the stated calories counts.
 */
fun labelNote(
    kcal: Double?, protein: Double?, carb: Double?, fat: Double?, fiber: Double?, alcoholic: Boolean
): LabelNote? {
    if (kcal == null) return LabelNote.NoCalories
    if (alcoholic || protein == null || carb == null || fat == null) return null
    val fibre = fiber ?: 0.0
    val lowest = protein * 4 + (carb - fibre).coerceAtLeast(0.0) * 4 + fat * 9
    val highest = protein * 4 + carb * 4 + fat * 9 + fibre * 6
    val gap = maxOf(lowest - kcal, kcal - highest)
    return if (gap > 20.0 && gap > kcal * 0.2) LabelNote.CaloriesDisagree else null
}
