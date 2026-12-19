package com.dirac.mactrack.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class NutrientTileData(
    val key: String,
    val label: String,
    val value: String,
    val fraction: Float,
    val color: Color,
    val range: NutrientRange? = null,
    val rawValue: Double = 0.0
)

enum class NutrientTileStyle { Today, Dashboard }

@Composable
fun NutrientTile(
    data: NutrientTileData,
    modifier: Modifier = Modifier,
    style: NutrientTileStyle = NutrientTileStyle.Today,
    onClick: () -> Unit
) {
    val dashboard = style == NutrientTileStyle.Dashboard
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (dashboard) 8.dp else 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(data.label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (dashboard) 1 else 2)
            Text(data.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            val trackColor = if (dashboard) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant
            val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
            if (data.range != null && data.range.max > 0.0) {
                val r = data.range
                // The bar runs past the max so intake above the limit is visible, not clipped at it.
                val scale = r.max * 1.25
                val minFrac = (r.min / scale).toFloat().coerceIn(0f, 1f)
                val maxFrac = (r.max / scale).toFloat().coerceIn(0f, 1f)
                val targetFrac = (r.target / scale).toFloat().coerceIn(0f, 1f)
                val valFrac = (data.rawValue / scale).toFloat().coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier.fillMaxWidth().height(if (dashboard) 6.dp else 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                ) {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(color = trackColor, size = size, cornerRadius = corner)
                    // Highlighted min..max healthy range band
                    val bandStart = size.width * minFrac
                    val bandWidth = (size.width * (maxFrac - minFrac)).coerceAtLeast(0f)
                    drawRect(
                        color = data.color.copy(alpha = 0.22f),
                        topLeft = Offset(bandStart, 0f),
                        size = Size(bandWidth, size.height)
                    )
                    // Current value fill
                    if (valFrac > 0f) {
                        drawRoundRect(
                            color = data.color,
                            size = Size(size.width * valFrac, size.height),
                            cornerRadius = corner
                        )
                    }
                    // Target tick mark
                    val tickX = (size.width * targetFrac).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                    drawLine(
                        color = tickColor,
                        start = Offset(tickX, 0f),
                        end = Offset(tickX, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            } else {
                LinearProgressIndicator(
                    progress = { data.fraction }, color = data.color,
                    trackColor = trackColor,
                    modifier = Modifier.fillMaxWidth().height(if (dashboard) 5.dp else 4.dp)
                        .clip(RoundedCornerShape(if (dashboard) 3.dp else 2.dp))
                )
            }
        }
    }
    Card(
        onClick = onClick,
        modifier = (if (dashboard) modifier else modifier.fillMaxWidth()).semantics { role = Role.Button },
        shape = if (dashboard) RoundedCornerShape(14.dp) else CardDefaults.shape,
        colors = if (dashboard) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else CardDefaults.cardColors()
    ) {
        content()
    }
}
