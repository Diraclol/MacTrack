package com.dirac.mactrack.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.dirac.mactrack.data.food.foodEmoji
import com.dirac.mactrack.ui.theme.CarbColor
import com.dirac.mactrack.ui.theme.FatColor
import com.dirac.mactrack.ui.theme.FoodDensity
import com.dirac.mactrack.ui.theme.FoodLayoutSettings
import com.dirac.mactrack.ui.theme.FoodTextSize
import com.dirac.mactrack.ui.theme.ProteinColor
import com.dirac.mactrack.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * Shared food-row content used by Food Log entries and the More -> Food layout live preview.
 */
@Composable
fun FoodRowContent(
    foodName: String,
    quantityLabel: String,
    proteinG: Double,
    carbG: Double,
    fatG: Double,
    calories: Double,
    layout: FoodLayoutSettings = FoodLayoutSettings(),
    isSelected: Boolean? = null,
    modifier: Modifier = Modifier
) {
    val verticalPadding = when (layout.density) {
        FoodDensity.Compact -> Spacing.xs
        FoodDensity.Regular -> Spacing.sm
        FoodDensity.Comfortable -> Spacing.md
    }
    val titleStyle = when (layout.textSize) {
        FoodTextSize.Smaller -> MaterialTheme.typography.bodySmall
        FoodTextSize.Regular -> MaterialTheme.typography.bodyMedium
        FoodTextSize.Bigger -> MaterialTheme.typography.titleSmall
    }
    val subtitleStyle = when (layout.textSize) {
        FoodTextSize.Smaller -> MaterialTheme.typography.labelSmall
        FoodTextSize.Regular -> MaterialTheme.typography.bodySmall
        FoodTextSize.Bigger -> MaterialTheme.typography.bodyMedium
    }
    val calorieStyle = when (layout.textSize) {
        FoodTextSize.Smaller -> MaterialTheme.typography.bodyMedium
        FoodTextSize.Regular -> MaterialTheme.typography.titleSmall
        FoodTextSize.Bigger -> MaterialTheme.typography.titleMedium
    }

    val p = "${proteinG.roundToInt()}P"
    val c = "${carbG.roundToInt()}C"
    val f = "${fatG.roundToInt()}F"
    val subtitle = buildAnnotatedString {
        append("$quantityLabel · ")
        if (layout.coloredMacros) {
            withStyle(SpanStyle(color = ProteinColor, fontWeight = FontWeight.Medium)) { append(p) }
            append(" ")
            withStyle(SpanStyle(color = CarbColor, fontWeight = FontWeight.Medium)) { append(c) }
            append(" ")
            withStyle(SpanStyle(color = FatColor, fontWeight = FontWeight.Medium)) { append(f) }
        } else {
            append("$p $c $f")
        }
    }

    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelected != null) Checkbox(checked = isSelected, onCheckedChange = null)
        FoodThumbnail(foodEmoji(foodName))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                foodName,
                style = titleStyle,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = subtitleStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                calories.roundToInt().toString(),
                style = calorieStyle,
                fontWeight = FontWeight.Bold
            )
            Text("cal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
