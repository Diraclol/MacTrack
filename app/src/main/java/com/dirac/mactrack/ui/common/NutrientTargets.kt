package com.dirac.mactrack.ui.common

data class NutrientRange(val min: Double, val target: Double, val max: Double)

// Soft daily reference intakes for the micronutrient bars — a display scale, not a user goal.
// Shared by the food log (Today), the dashboard nutrient tiles, and the nutrient detail screen so
// every bar fills against the same reference. Common adult daily values (mg, except fibre in g).
object NutrientTargets {
    const val SodiumMg = 2300.0
    const val PotassiumMg = 3400.0
    const val FiberG = 28.0
    const val CaffeineMg = 400.0

    // Standard adult DRI/FDA reference ranges (min / target / max) for Dashboard range bars.
    val SodiumRange = NutrientRange(min = 500.0, target = 1500.0, max = 2300.0)
    val PotassiumRange = NutrientRange(min = 2600.0, target = 3400.0, max = 4700.0)
    val FiberRange = NutrientRange(min = 25.0, target = 28.0, max = 38.0)
    val CaffeineRange = NutrientRange(min = 0.0, target = 200.0, max = 400.0)
}
