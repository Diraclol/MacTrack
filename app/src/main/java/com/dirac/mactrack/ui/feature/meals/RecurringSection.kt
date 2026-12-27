package com.dirac.mactrack.ui.feature.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dirac.mactrack.data.entity.EVERY_DAY
import com.dirac.mactrack.data.entity.RecurringMeal
import com.dirac.mactrack.data.entity.weekdayBit
import com.dirac.mactrack.ui.common.SectionCardHeader
import com.dirac.mactrack.ui.common.TrackerChip
import com.dirac.mactrack.ui.common.TrackerPanel
import com.dirac.mactrack.ui.common.hourLabel
import com.dirac.mactrack.ui.theme.WeekStart
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val NEW_RULE = "new"

private fun shortName(day: DayOfWeek, locale: Locale) = day.getDisplayName(TextStyle.SHORT, locale)

// "Every day", or the chosen days in the order the user's week runs.
internal fun weekdaysLabel(weekdays: Int, weekStart: WeekStart, locale: Locale = Locale.getDefault()): String =
    if (weekdays == EVERY_DAY) "Every day"
    else weekStart.days.filter { weekdays and weekdayBit(it) != 0 }.joinToString(", ") { shortName(it, locale) }

// The meal's repeat rules. Each change is saved right away, apart from the meal's own Save.
@Composable
internal fun RecurringSection(
    rules: List<RecurringMeal>,
    weekStart: WeekStart,
    onSave: (existing: RecurringMeal?, hour: Int, weekdays: Int) -> Unit,
    onRemove: (RecurringMeal) -> Unit
) {
    // The id of the rule being edited, NEW_RULE while adding one, or null.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    TrackerPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionCardHeader("Repeat", onAdd = { editing = NEW_RULE }, addLabel = "Add repeat")
            Text(
                "Suggests this meal in today's food log. Nothing is logged until you tap it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            rules.forEach { rule ->
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable(onClickLabel = "Edit repeat") { editing = rule.id }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(hourLabel(rule.hour), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        weekdaysLabel(rule.weekdays, weekStart),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val rule = rules.firstOrNull { it.id == editing }
    if (rule != null || editing == NEW_RULE) {
        RecurringDialog(
            rule = rule,
            weekStart = weekStart,
            onDismiss = { editing = null },
            onSave = { hour, weekdays ->
                editing = null
                onSave(rule, hour, weekdays)
            },
            onRemove = {
                editing = null
                rule?.let(onRemove)
            }
        )
    }
}

@Composable
private fun RecurringDialog(
    rule: RecurringMeal?,
    weekStart: WeekStart,
    onDismiss: () -> Unit,
    onSave: (hour: Int, weekdays: Int) -> Unit,
    onRemove: () -> Unit
) {
    var hour by rememberSaveable { mutableIntStateOf(rule?.hour ?: 8) }
    var weekdays by rememberSaveable { mutableIntStateOf(rule?.weekdays ?: 0) }
    var showHours by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule == null) "Add repeat" else "Edit repeat") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Time")
                Box {
                    OutlinedButton(onClick = { showHours = true }) { Text(hourLabel(hour)) }
                    DropdownMenu(
                        expanded = showHours,
                        onDismissRequest = { showHours = false },
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        for (choice in 0..23) {
                            DropdownMenuItem(text = { Text(hourLabel(choice)) }, onClick = {
                                hour = choice
                                showHours = false
                            })
                        }
                    }
                }
                Text("Days")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    weekStart.days.forEach { day ->
                        TrackerChip(
                            selected = weekdays and weekdayBit(day) != 0,
                            onClick = { weekdays = weekdays xor weekdayBit(day) }
                        ) { Text(shortName(day, Locale.getDefault())) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = weekdays != 0, onClick = { onSave(hour, weekdays) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (rule != null) {
                    TextButton(onClick = onRemove) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
