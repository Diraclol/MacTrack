package com.dirac.mactrack.ui.feature.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.dirac.mactrack.ui.common.TrackerPanel
import com.dirac.mactrack.ui.common.TrackerChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.data.dao.DailyTotals
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.ui.common.BackBar
import com.dirac.mactrack.ui.theme.CalorieColor
import com.dirac.mactrack.ui.theme.CarbColor
import com.dirac.mactrack.ui.theme.FatColor
import com.dirac.mactrack.ui.theme.ProteinColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private fun metricValue(d: DailyTotals, m: TrendMetric): Double = when (m) {
    TrendMetric.CALORIES -> d.calories
    TrendMetric.PROTEIN -> d.proteinG
    TrendMetric.CARBS -> d.carbG
    TrendMetric.FAT -> d.fatG
}

private fun metricGoal(g: Goal?, m: TrendMetric): Double = when (m) {
    TrendMetric.CALORIES -> g?.calorieGoal ?: 0.0
    TrendMetric.PROTEIN -> g?.proteinGoalG ?: 0.0
    TrendMetric.CARBS -> g?.carbGoalG ?: 0.0
    TrendMetric.FAT -> g?.fatGoalG ?: 0.0
}

private fun metricColor(m: TrendMetric): Color = when (m) {
    TrendMetric.CALORIES -> CalorieColor
    TrendMetric.PROTEIN -> ProteinColor
    TrendMetric.CARBS -> CarbColor
    TrendMetric.FAT -> FatColor
}

private val trendDateFormat = DateTimeFormatter.ofPattern("MMM d")
private fun trendDateLabel(date: String) = runCatching { LocalDate.parse(date).format(trendDateFormat) }.getOrDefault(date)

@Composable
fun TrendsScreen(onBack: () -> Unit = {}, modifier: Modifier = Modifier) {
    val vm: TrendsViewModel = viewModel(factory = TrendsViewModel.Factory)
    val period by vm.period.collectAsState()
    val metric by vm.metric.collectAsState()
    val daily by vm.daily.collectAsState()
    val goal by vm.goal.collectAsState()

    val values = daily.map { metricValue(it, metric) }
    val avg = if (daily.isNotEmpty()) values.sum() / daily.size else 0.0
    val goalVal = metricGoal(goal, metric)
    val color = metricColor(metric)

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BackBar("Trends", onBack)

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrendMetric.entries.forEach { m ->
                TrackerChip(selected = metric == m, onClick = { vm.setMetric(m) }, label = { Text(m.label) })
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrendPeriod.entries.forEach { p ->
                TrackerChip(selected = period == p, onClick = { vm.setPeriod(p) }, label = { Text(p.label) })
            }
        }

        TrackerPanel(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Daily average", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (daily.isEmpty()) "—" else "${avg.roundToInt()} ${metric.unit}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (daily.isEmpty()) "No logged days in this period" else "Based on ${daily.size} logged day${if (daily.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (values.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (goalVal > 0.0) {
                            Text("Goal ${goalVal.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Max ${(values.maxOrNull() ?: 0.0).roundToInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TrendBarChart(values, goalVal, avg, color, Modifier.fillMaxWidth().height(200.dp))
                    val firstDate = daily.first().date
                    val lastDate = daily.last().date
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (firstDate == lastDate) Arrangement.Center else Arrangement.SpaceBetween
                    ) {
                        Text(trendDateLabel(firstDate), style = MaterialTheme.typography.labelSmall)
                        if (lastDate != firstDate) {
                            Text(trendDateLabel(lastDate), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendBarChart(values: List<Double>, goal: Double, avg: Double, color: Color, modifier: Modifier = Modifier) {
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val maxV = maxOf(values.max(), goal, avg, 1.0)
        val slot = size.width / values.size
        val barWidth = (slot * 0.8f).coerceAtMost(24.dp.toPx())
        for (step in 1..4) {
            val y = size.height * step / 4f
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        values.forEachIndexed { i, v ->
            val h = (v.coerceAtLeast(0.0) / maxV).toFloat() * size.height
            if (h == 0f) return@forEachIndexed
            val x = i * slot + (slot - barWidth) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(minOf(3.dp.toPx(), barWidth / 2f, h / 2f))
            )
        }
        if (goal > 0.0) {
            val gy = size.height - (goal / maxV).toFloat() * size.height
            drawLine(goalColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
        }
        if (avg > 0.0) {
            // Dashed line at the period average.
            val ay = size.height - (avg / maxV).toFloat() * size.height
            drawLine(
                color, Offset(0f, ay), Offset(size.width, ay), strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
            )
        }
    }
}
