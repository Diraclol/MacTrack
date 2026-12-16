package com.dirac.mactrack.ui.theme

enum class FoodTextSize { Smaller, Regular, Bigger }

enum class FoodDensity { Compact, Regular, Comfortable }

data class FoodLayoutSettings(
    val textSize: FoodTextSize = FoodTextSize.Regular,
    val coloredMacros: Boolean = true,
    val density: FoodDensity = FoodDensity.Regular
)
