package com.dirac.mactrack.ui.feature.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.dirac.mactrack.data.dao.DailyTotals
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.ui.common.TrackerPanel
import com.dirac.mactrack.ui.theme.CalorieColor
import com.dirac.mactrack.ui.theme.CarbColor
import com.dirac.mactrack.ui.theme.FatColor
import com.dirac.mactrack.ui.theme.ProteinColor
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private enum class IntakeMetric(
    val label: String,
    val unit: String,
    val color: Color,
    val amount: (DailyTotals) -> Double,
    val target: (Goal) -> Double
) {
    Protein("Protein", "g", ProteinColor, DailyTotals::proteinG, Goal::proteinGoalG),
    Carbs("Carbs", "g", CarbColor, DailyTotals::carbG, Goal::carbGoalG),
    Fat("Fat", "g", FatColor, DailyTotals::fatG, Goal::fatGoalG),
    Calories("Calories", "kcal", CalorieColor, DailyTotals::calories, Goal::calorieGoal)
}

@Composable
internal fun WeeklyIntakeCard(days: List<DashboardIntakeDay>, onOpenTrends: () -> Unit) {
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedDay = days.firstOrNull { it.date.toString() == selectedDate }
    val loggedDays = remember(days) { days.filter { it.intake != null } }
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()) }

    TrackerPanel(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("7-day intake average", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenTrends) { Text("See trends") }
            }
            if (days.isNotEmpty()) {
                val scale = remember(days) {
                    days.maxOf { maxOf(it.intake?.calories ?: 0.0, it.goal?.calorieGoal ?: 0.0) }
                        .coerceAtLeast(1.0) * 1.10
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    days.forEach { day ->
                        val isSelected = day == selectedDay
                        IntakeDayColumn(day, scale, isSelected, Modifier.weight(1f)) {
                            selectedDate = if (isSelected) null else day.date.toString()
                        }
                    }
                }
                if (days.any { it.goal?.calorieGoal?.let { goal -> goal > 0 } == true }) {
                    Text("Lines mark calorie targets.", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    selectedDay?.date?.format(dateFormat) ?: "Week average · ${loggedDays.size} of 7 days logged",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IntakeMetric.entries.forEach { metric ->
                        val average = loggedDays.mapNotNull { it.intake?.let(metric.amount) }
                            .takeIf { it.isNotEmpty() }?.average()
                        val target = if (selectedDay != null) selectedDay.goal?.let(metric.target)
                        else loggedDays.mapNotNull { it.goal?.let(metric.target) }.takeIf { it.isNotEmpty() }?.average()
                        val amount = if (selectedDay != null) selectedDay.intake?.let(metric.amount) else average
                        IntakeSummary(metric, amount, target, if (selectedDay != null) average else null,
                            isWeek = selectedDay == null, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun IntakeDayColumn(
    day: DashboardIntakeDay,
    scale: Double,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val intake = day.intake
    val goal = day.goal?.calorieGoal?.takeIf { it > 0.0 }
    val consumed = intake?.calories?.coerceAtLeast(0.0) ?: 0.0
    val targetMet = goal != null && intake != null && consumed >= goal
    val description = day.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    val stateLabel = buildString {
        append(if (intake == null) "No intake logged" else "${consumed.roundToInt()} kcal logged")
        if (goal != null) append(", target ${goal.roundToInt()} kcal")
        if (targetMet) append(", target reached")
    }
    val targetColor = if (targetMet) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
    val fallback = MaterialTheme.colorScheme.outlineVariant
    val selectedColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val weekdayColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(selectedColor)
            .selectable(selected, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                stateDescription = stateLabel
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(Modifier.fillMaxWidth().height(108.dp)) {
            val width = size.width * 0.60f
            val x = (size.width - width) / 2
            val barHeight = (consumed / scale).toFloat() * size.height
            if (intake != null && barHeight > 0f) {
                // Calorie height comes from the log; slice heights show the macro energy mix.
                // Leave any calories without a macro breakdown in the neutral bar color.
                val protein = (intake.proteinG * 4).coerceAtLeast(0.0)
                val carbs = (intake.carbG * 4).coerceAtLeast(0.0)
                val fat = (intake.fatG * 9).coerceAtLeast(0.0)
                val energy = maxOf(consumed, protein + carbs + fat)
                drawRect(fallback, Offset(x, size.height - barHeight), Size(width, barHeight))
                var bottom = size.height
                fun segment(calories: Double, color: Color) {
                    val height = (calories / energy).toFloat() * barHeight
                    if (height > 0) {
                        drawRect(color, Offset(x, bottom - height), Size(width, height))
                        bottom -= height
                    }
                }
                segment(protein, ProteinColor)
                segment(carbs, CarbColor)
                segment(fat, FatColor)
            }
            if (goal != null) {
                val y = size.height * (1 - (goal / scale).toFloat())
                val margin = size.width * 0.09f
                drawLine(targetColor, Offset(margin, y), Offset(size.width - margin, y),
                    strokeWidth = if (targetMet) 3.dp.toPx() else 1.dp.toPx())
            }
        }
        Text(day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall, color = weekdayColor, maxLines = 1)
    }
}

@Composable
private fun IntakeSummary(
    metric: IntakeMetric,
    amount: Double?,
    target: Double?,
    average: Double?,
    isWeek: Boolean,
    modifier: Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(6.dp).background(metric.color, CircleShape))
            Text(metric.label, style = MaterialTheme.typography.labelSmall)
        }
        Text(
            amount?.let { "${it.roundToInt()} ${metric.unit}" } ?: "—",
            style = MaterialTheme.typography.titleSmall
        )
        if (target != null) {
            val label = if (isWeek) "Avg target" else "Target"
            Text("$label ${target.roundToInt()}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (average != null) {
            Text("Avg ${average.roundToInt()}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
