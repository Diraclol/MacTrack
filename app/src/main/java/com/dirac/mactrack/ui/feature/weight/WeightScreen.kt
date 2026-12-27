package com.dirac.mactrack.ui.feature.weight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.dirac.mactrack.ui.common.parseWeightKg
import com.dirac.mactrack.ui.common.WEIGHT_ERROR
import androidx.compose.material3.SelectableDates
import androidx.compose.runtime.key
import com.dirac.mactrack.ui.common.TrackerPanel
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.dirac.mactrack.ui.common.TrackerChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.data.entity.WeightEntry
import com.dirac.mactrack.domain.calc.WeightTrendPoint
import com.dirac.mactrack.domain.calc.since
import com.dirac.mactrack.domain.calc.weightTrend
import com.dirac.mactrack.ui.common.BackBar
import com.dirac.mactrack.ui.common.oneDecimal
import com.dirac.mactrack.ui.feature.more.WeightViewModel
import java.time.LocalDate

private enum class WeightRange(val label: String, val days: Long?) {
    M1("1M", 30), M3("3M", 90), Y1("1Y", 365), ALL("All", null)
}

@Composable
fun WeightScreen(onBack: () -> Unit = {}, modifier: Modifier = Modifier) {
    val viewModel: WeightViewModel = viewModel(factory = WeightViewModel.Factory)
    val weights by viewModel.weights.collectAsState()
    val today by viewModel.today.collectAsState()
    var range by rememberSaveable { mutableStateOf(WeightRange.M3) }
    var showLog by rememberSaveable { mutableStateOf(false) }

    // History includes old invalid rows so they can still be reviewed or deleted.
    val cutoffDate = range.days?.let { today.minusDays(it) }
    val cutoff = cutoffDate?.toString()
    val history = weights.filter { cutoff == null || it.date >= cutoff }
    val valid = remember(weights, today) { weights.filter { it.isUsableOn(today) } }
    val shown = valid.filter { cutoff == null || it.date >= cutoff }
    // Computed over the whole history, then cut, so the range never changes a date's trend value.
    val trend = remember(weights, today) { weightTrend(weights, today) }
    val shownTrend = trend.since(cutoffDate)
    val latest = valid.lastOrNull()
    val previous = valid.getOrNull(valid.lastIndex - 1)

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        BackBar("Weight", onBack)

        TrackerPanel(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    WeightFigure("Current", latest?.weightKg, Modifier.weight(1f))
                    WeightFigure("Trend", trend.lastOrNull()?.trendKg, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val change = if (latest != null && previous != null) {
                        val delta = latest.weightKg - previous.weightKg
                        val sign = if (delta > 0) "+" else ""
                        "$sign${oneDecimal(delta)} kg since last"
                    } else ""
                    Text(
                        change,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { showLog = true }) { Text("Log weight") }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeightRange.entries.forEach { r ->
                TrackerChip(selected = range == r, onClick = { range = r }, label = { Text(r.label) })
            }
        }

        TrackerPanel(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    if (valid.size < 2 || shown.isEmpty()) {
                        Text(
                            if (valid.size < 2) "Log at least two weigh-ins to see a trend." else "No weigh-ins in this range.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        WeightGraph(shown, shownTrend, modifier = Modifier.fillMaxSize())
                    }
                }
                // Start / end of the visible window, so the range (1M vs 3M ...) has a time reference.
                if (valid.size >= 2 && shown.isNotEmpty()) {
                    val firstDate = shown.first().date
                    val lastDate = shown.last().date
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 40.dp, top = 6.dp),
                        horizontalArrangement = if (firstDate == lastDate) Arrangement.Center else Arrangement.SpaceBetween
                    ) {
                        Text(firstDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (firstDate != lastDate) {
                            Text(lastDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    WeightLegend(Modifier.padding(start = 40.dp, top = 8.dp))
                }
            }
        }

        Text(
            "History",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
        )
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items = history.reversed(), key = { it.id }) { entry ->
                TrackerPanel(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                            Text("${oneDecimal(entry.weightKg)} kg", style = MaterialTheme.typography.titleMedium)
                            Text(entry.date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!entry.isUsableOn(today)) {
                                Text("Excluded from goals and trends", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteWeight(entry) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete weigh-in from ${entry.date}")
                        }
                    }
                }
            }
        }
    }

    if (showLog) {
        WeightLogDialog(
            current = latest?.weightKg,
            today = today,
            onSave = { w, d -> viewModel.logWeight(w, d); showLog = false },
            onDismiss = { showLog = false }
        )
    }
}

@Composable
private fun WeightFigure(label: String, kg: Double?, modifier: Modifier = Modifier) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            kg?.let { "${oneDecimal(it)} kg" } ?: "—",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WeightLegend(modifier: Modifier = Modifier) {
    val dotColor = MaterialTheme.colorScheme.outline
    val lineColor = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(8.dp)) { drawCircle(dotColor) }
        Text("Weigh-ins", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.padding(start = 10.dp).size(width = 16.dp, height = 3.dp)) {
            drawLine(lineColor, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = size.height)
        }
        Text("Smoothed trend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// Spoken in place of the drawing. Both lists are oldest first and not empty.
internal fun weightGraphDescription(points: List<WeightEntry>, trend: List<WeightTrendPoint>): String {
    val low = oneDecimal(points.minOf { it.weightKg })
    val high = oneDecimal(points.maxOf { it.weightKg })
    val first = points.first().date
    val last = points.last().date
    val dates = if (first == last) "on $first" else "from $first to $last"
    val count = if (points.size == 1) "1 weigh-in" else "${points.size} weigh-ins"
    val weights = if (low == high) "at $low kg" else "between $low and $high kg"
    val trendStart = oneDecimal(trend.first().trendKg)
    val trendEnd = oneDecimal(trend.last().trendKg)
    val trendText = if (trend.size == 1) "Smoothed trend $trendEnd kg." else "Smoothed trend from $trendStart to $trendEnd kg."
    return "Weight chart $dates. $count $weights. $trendText"
}

// Weigh-ins are muted points; the smoothed trend is the prominent line over them.
@Composable
private fun WeightGraph(points: List<WeightEntry>, trend: List<WeightTrendPoint>, modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.primary
    val dotColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()

    val days = points.map { LocalDate.parse(it.date).toEpochDay() }
    // The trend can sit outside the visible weigh-ins when it carries weight from before the range.
    val minW = minOf(points.minOf { it.weightKg }, trend.minOf { it.trendKg })
    val maxW = maxOf(points.maxOf { it.weightKg }, trend.maxOf { it.trendKg })
    // Pad the weight axis a little so points aren't glued to the top/bottom edges, and so a flat
    // series (min == max) still draws a readable band.
    val padW = ((maxW - minW) * 0.1).takeIf { it > 0.0 } ?: 1.0
    val axisMax = maxW + padW
    val axisMin = minW - padW
    val axisSpan = (axisMax - axisMin).takeIf { it > 0.0 } ?: 1.0
    val minX = days.min()
    val maxX = days.max()
    val xSpan = maxX - minX
    val description = remember(points, trend) { weightGraphDescription(points, trend) }

    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)

    Canvas(modifier = modifier.semantics { contentDescription = description }) {
        val gutter = 40.dp.toPx()          // left space for the weight-axis labels
        val padV = 8.dp.toPx()
        val plotW = size.width - gutter
        val plotH = size.height - 2 * padV
        fun y(weight: Double): Float = padV + (1f - ((weight - axisMin) / axisSpan).toFloat()) * plotH
        // A single date has no span, so it sits in the middle of the plot.
        fun x(day: Long): Float = gutter + (if (xSpan == 0L) 0.5f else (day - minX).toFloat() / xSpan) * plotW

        // Three horizontal reference lines with their kg values: max, midpoint, min of the padded axis.
        listOf(axisMax, (axisMax + axisMin) / 2.0, axisMin).forEach { w ->
            val gy = y(w)
            drawLine(gridColor, Offset(gutter, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            val tl = measurer.measure(oneDecimal(w), labelStyle)
            drawText(tl, topLeft = Offset(gutter - tl.size.width - 6.dp.toPx(), gy - tl.size.height / 2f))
        }

        points.indices.forEach { drawCircle(dotColor, radius = 4.dp.toPx(), center = Offset(x(days[it]), y(points[it].weightKg))) }

        val strokeWidth = 3.dp.toPx()
        if (xSpan == 0L) {
            // One date cannot form a line, so mark its trend value with a short dash.
            val center = Offset(x(minX), y(trend.last().trendKg))
            val half = Offset(12.dp.toPx(), 0f)
            drawLine(lineColor, center - half, center + half, strokeWidth, StrokeCap.Round)
        } else {
            val path = Path()
            trend.forEachIndexed { i, point ->
                val px = x(point.date.toEpochDay())
                val py = y(point.trendKg)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, color = lineColor, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightLogDialog(current: Double?, today: LocalDate, onSave: (Double, LocalDate) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current?.let { oneDecimal(it) } ?: "") }
    val weight = parseWeightKg(text)
    val invalid = text.isNotBlank() && weight == null
    var date by rememberSaveable { mutableStateOf(today) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log weight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Weight (kg)") },
                    isError = invalid,
                    supportingText = if (invalid) ({ Text(WEIGHT_ERROR) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                // Tap the date to backfill a weigh-in from a past day.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Date", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { showDatePicker = true }) {
                        Text(if (date == today) "Today" else date.toString())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { weight?.let { onSave(it, date) } }, enabled = weight != null && date <= today) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) key(today) {
        // The picker works in UTC millis; convert with ZoneOffset.UTC both ways so the day never shifts.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.toEpochDay() * 86_400_000L,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) =
                        utcTimeMillis <= today.toEpochDay() * 86_400_000L
                    override fun isSelectableYear(year: Int) = year <= today.year
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        date = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
