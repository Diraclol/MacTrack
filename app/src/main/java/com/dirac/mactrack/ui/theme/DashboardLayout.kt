package com.dirac.mactrack.ui.theme

internal enum class DashboardSection(val label: String) {
    WeeklyIntake("Weekly Intake"),
    Nutrients("Nutrients"),
    FoodLogging("Food Logging"),
    Weight("Weight")
}

internal data class DashboardLayout(
    val order: List<DashboardSection>,
    val hidden: Set<DashboardSection>
)
