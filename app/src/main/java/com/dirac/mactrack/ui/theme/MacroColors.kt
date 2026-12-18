package com.dirac.mactrack.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

// Fixed accent colors for macros and micronutrients, shared across every screen so the pills, rings,
// bars, and charts read consistently. These are brand accents, NOT MaterialTheme roles -- they stay
// the same in light and dark themes.
val ProteinColor = Color(0xFFE91E63)
val CarbColor = Color(0xFF2196F3)
val FatColor = Color(0xFF4CAF50)
val CalorieColor = Color(0xFFFF9800)

val SodiumColor = Color(0xFF26A69A)
val PotassiumColor = Color(0xFF66BB6A)
val FiberColor = Color(0xFF42A5F5)
val CaffeineColor = Color(0xFFAB47BC)

// Going over a nutrition goal is neutral, not an error. Follow the active theme for contrast.
val OverGoalColor: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
