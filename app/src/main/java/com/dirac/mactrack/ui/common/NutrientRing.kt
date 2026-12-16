package com.dirac.mactrack.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

// Drawing only: callers own the labels, dimensions, goal arithmetic and over-goal colour.
// Stroke is in pixels to preserve the original food-detail/editor appearance.
@Composable
internal fun NutrientRing(
    fraction: Float,
    color: Color,
    trackColor: Color,
    strokePx: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val diameter = size.minDimension - strokePx
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(width = strokePx))
        if (fraction > 0f) {
            drawArc(color, -90f, 360f * fraction, false, topLeft, arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round))
        }
    }
}
