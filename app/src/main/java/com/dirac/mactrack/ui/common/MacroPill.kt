package com.dirac.mactrack.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class MacroPillStyle { Outlined, Filled }

@Composable
fun MacroPill(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    style: MacroPillStyle = MacroPillStyle.Outlined
) {
    val filled = style == MacroPillStyle.Filled
    val shape = RoundedCornerShape(50)
    val textColor = if (filled) Color(0xFF10130F) else color
    Row(
        modifier = modifier.clip(shape)
            .then(if (filled) Modifier.background(color) else Modifier.border(1.dp, color.copy(alpha = 0.5f), shape))
            .padding(horizontal = if (filled) 12.dp else 8.dp, vertical = if (filled) 4.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = textColor, modifier = Modifier.size(12.dp))
        Text(text, style = if (filled) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
            fontWeight = if (filled) FontWeight.SemiBold else null, color = textColor)
    }
}
