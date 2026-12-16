package com.dirac.mactrack.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class NutrientTileData(
    val key: String, val label: String, val value: String, val fraction: Float, val color: Color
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
            LinearProgressIndicator(
                progress = { data.fraction }, color = data.color,
                trackColor = if (dashboard) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(if (dashboard) 5.dp else 4.dp)
                    .clip(RoundedCornerShape(if (dashboard) 3.dp else 2.dp))
            )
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
