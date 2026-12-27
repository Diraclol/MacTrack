package com.dirac.mactrack.ui.feature.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dirac.mactrack.data.entity.NamedRecurringMeal
import com.dirac.mactrack.ui.theme.Spacing
import java.time.LocalDate

// A recurring meal waiting in one hour of the given day. It is not a log entry and has no nutrition,
// so nothing that adds up food can count it.
internal data class RecurringSuggestion(
    val ruleId: String,
    val mealId: String,
    val mealName: String,
    val hour: Int,
    val date: LocalDate,
    val needsRepair: Boolean
)

// Only for today: a past day is over, and a future day can still change.
internal fun recurringSuggestions(
    viewed: LocalDate,
    today: LocalDate,
    rules: List<NamedRecurringMeal>,
    incompleteMeals: Collection<String>
): List<RecurringSuggestion> {
    if (viewed != today) return emptyList()
    return rules.filter { (rule, _) -> rule.repeatsOn(today.dayOfWeek) && rule.handledDate != today.toString() }
        .map { (rule, name) ->
            RecurringSuggestion(rule.id, rule.templateId, name, rule.hour, today, rule.templateId in incompleteMeals)
        }
}

// Outlined and grey, so it can't be mistaken for logged food.
@Composable
internal fun RecurringSuggestionCard(
    suggestion: RecurringSuggestion,
    enabled: Boolean,
    onLog: () -> Unit,
    onSkip: () -> Unit,
    onRepair: () -> Unit
) {
    val repair = suggestion.needsRepair
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    enabled = enabled,
                    onClickLabel = if (repair) "Repair ${suggestion.mealName}" else "Log ${suggestion.mealName}",
                    onClick = if (repair) onRepair else onLog
                )
                .padding(start = Spacing.md, top = Spacing.xs, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    suggestion.mealName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (repair) "Missing ingredient" else "Tap to log",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (repair) TextButton(onClick = onRepair, enabled = enabled) { Text("Repair") }
            TextButton(onClick = onSkip, enabled = enabled) { Text("Skip today") }
        }
    }
}
