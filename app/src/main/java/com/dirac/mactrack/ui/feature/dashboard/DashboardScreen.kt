package com.dirac.mactrack.ui.feature.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import com.dirac.mactrack.ui.common.ScreenHeading
import com.dirac.mactrack.ui.common.TrackerPanel
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.dirac.mactrack.ui.common.NutrientTile
import com.dirac.mactrack.ui.common.NutrientTileData
import com.dirac.mactrack.ui.common.NutrientTileStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.R
import com.dirac.mactrack.data.entity.WeightEntry
import com.dirac.mactrack.ui.common.ProfileAvatar
import com.dirac.mactrack.ui.theme.ThemeViewModel
import com.dirac.mactrack.ui.theme.DashboardSection
import com.dirac.mactrack.ui.theme.SodiumColor
import com.dirac.mactrack.ui.theme.PotassiumColor
import com.dirac.mactrack.ui.theme.FiberColor
import com.dirac.mactrack.ui.theme.CaffeineColor
import java.time.LocalDate
import kotlin.math.roundToInt
import java.time.format.TextStyle
import java.util.Locale
import com.dirac.mactrack.ui.common.NutrientTargets
import com.dirac.mactrack.ui.common.oneDecimal

@Composable
fun DashboardScreen(
    modifier: Modifier = Modifier,
    onOpenProfile: () -> Unit = {},
    onOpenTrends: () -> Unit = {},
    onOpenNutrient: (String) -> Unit = {},
    onOpenStreak: () -> Unit = {},
    onOpenWeight: () -> Unit = {},
    onAddFood: () -> Unit = {},
    onScanFood: () -> Unit = {}
) {
    val viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory)
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val goal by viewModel.goal.collectAsState()
    val avatar by themeViewModel.avatar.collectAsState()
    val avatarPhoto by themeViewModel.avatarPhotoPath.collectAsState()
    val weeklyIntake by viewModel.weeklyIntake.collectAsState()
    val todayEntries by viewModel.todayEntries.collectAsState()
    val today by viewModel.today.collectAsState()
    val weeklyNutrientAvg by viewModel.weeklyNutrientAvg.collectAsState()
    val loggedDates by viewModel.loggedDates.collectAsState()
    val weights by viewModel.weights.collectAsState()
    val layout by themeViewModel.dashboardLayout.collectAsState()
    var customize by remember { mutableStateOf(false) }
    val visibleSections = remember(layout) { layout.order.filterNot { it in layout.hidden } }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val dateLabel = "${today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}, " +
                    "${today.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${today.dayOfMonth}"
            ScreenHeading("Dashboard", subtitle = dateLabel) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { customize = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = "Customize Dashboard")
                    }
                    ProfileAvatar(
                        emoji = avatar,
                        photoPath = avatarPhoto,
                        size = 40.dp,
                        emojiStyle = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.clickable { onOpenProfile() }
                    )
                }
            }
        }
        item {
            TrackerPanel(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Today", style = MaterialTheme.typography.labelMedium)
                    val calories = todayEntries.sumOf { it.calories }.roundToInt()
                    Text("$calories cal", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        goal?.let { "of ${it.calorieGoal.roundToInt()} cal daily target" } ?: "Logged today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onAddFood, modifier = Modifier.weight(1f)) { Text("Add food") }
                        OutlinedButton(onClick = onScanFood, modifier = Modifier.weight(1f)) { Text("Scan barcode") }
                    }
                }
            }
        }
        items(visibleSections, key = { it.name }) { section ->
            when (section) {
                DashboardSection.WeeklyIntake -> WeeklyIntakeCard(days = weeklyIntake, onOpenTrends = onOpenTrends)
                DashboardSection.Nutrients -> NutrientCard(avg = weeklyNutrientAvg, onOpenNutrient = onOpenNutrient)
                DashboardSection.FoodLogging -> FoodStreakCard(today = today, loggedDates = loggedDates.toSet(), onClick = onOpenStreak)
                DashboardSection.Weight -> WeightTrendCard(weights = weights, onClick = onOpenWeight)
            }
        }
    }
    if (customize) {
        DashboardCustomization(layout, onDismiss = { customize = false }, onSave = {
            themeViewModel.setDashboardLayout(it)
            customize = false
        })
    }
}

// The dashboard nutrients section: same tile look as the food log's nutrient box, but bigger — a 2x2
// grid of tappable tiles (7-day average vs each soft daily reference), inside a card with a See more
// header. Each tile opens that nutrient's detail.
@Composable
private fun NutrientCard(avg: NutrientAvg, onOpenNutrient: (String) -> Unit) {
    val tiles = listOf(
        NutrientTileData("sodium", "Sodium", "${avg.sodiumMg.roundToInt()} mg", (avg.sodiumMg / NutrientTargets.SodiumMg).coerceIn(0.0, 1.0).toFloat(), SodiumColor, NutrientTargets.SodiumRange, avg.sodiumMg),
        NutrientTileData("potassium", "Potassium", "${avg.potassiumMg.roundToInt()} mg", (avg.potassiumMg / NutrientTargets.PotassiumMg).coerceIn(0.0, 1.0).toFloat(), PotassiumColor, NutrientTargets.PotassiumRange, avg.potassiumMg),
        NutrientTileData("fiber", "Fiber", "${avg.fiberG.roundToInt()} g", (avg.fiberG / NutrientTargets.FiberG).coerceIn(0.0, 1.0).toFloat(), FiberColor, NutrientTargets.FiberRange, avg.fiberG),
        NutrientTileData("caffeine", "Caffeine", "${avg.caffeineMg.roundToInt()} mg", (avg.caffeineMg / NutrientTargets.CaffeineMg).coerceIn(0.0, 1.0).toFloat(), CaffeineColor, NutrientTargets.CaffeineRange, avg.caffeineMg)
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardSectionHeader("7-day nutrient average", "See all nutrients") { onOpenNutrient("sodium") }
            // One compact row of four (instead of a 2x2 grid) so the card is short enough to leave the
            // Food Logging card visible on the dashboard.
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.forEach { t ->
                    NutrientTile(t, Modifier.weight(1f), style = NutrientTileStyle.Dashboard) { onOpenNutrient(t.key) }
                }
            }
            if (avg.days == 0) {
                Text(
                    "Log food to see your weekly nutrient average.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FoodStreakCard(today: LocalDate, loggedDates: Set<String>, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DashboardSectionHeader("Food Logging", "See all food logging days", onClick)
            Text("Last 30 days", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val days = (0 until 30).map { today.minusDays((29 - it).toLong()).toString() }
            val filled = MaterialTheme.colorScheme.primary
            val empty = MaterialTheme.colorScheme.surfaceVariant
            days.chunked(10).forEach { rowDays ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    rowDays.forEach { d ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (d in loggedDates) filled else empty)
                        )
                    }
                }
            }
            val count = days.count { it in loggedDates }
            Text("$count / 30 days logged", style = MaterialTheme.typography.bodySmall)
        }
    }
}

// Optional dashboard card (toggled in More -> Display): current weight + a compact trend line.
@Composable
private fun WeightTrendCard(weights: List<WeightEntry>, onClick: () -> Unit) {
    val sorted = weights.sortedBy { it.date }
    val latest = sorted.lastOrNull()
    val prev = if (sorted.size >= 2) sorted[sorted.size - 2] else null
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DashboardSectionHeader("Weight", "See all weight entries", onClick)
            latest?.let {
                Text("${oneDecimal(it.weightKg)} kg", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (sorted.size < 2) {
                Text(
                    "Log at least two weigh-ins to see a trend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val lineColor = MaterialTheme.colorScheme.primary
                Box(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                    WeightSparkline(sorted, lineColor, Modifier.fillMaxSize())
                }
                prev?.let {
                    val delta = latest!!.weightKg - it.weightKg
                    val sign = if (delta > 0) "+" else ""
                    Text(
                        "$sign${oneDecimal(delta)} kg since last",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WeightSparkline(points: List<WeightEntry>, color: Color, modifier: Modifier) {
    val days = points.map { LocalDate.parse(it.date).toEpochDay() }
    val minW = points.minOf { it.weightKg }
    val maxW = points.maxOf { it.weightKg }
    val span = (maxW - minW).takeIf { it > 0.0 } ?: 1.0
    val minX = days.min()
    val maxX = days.max()
    val xSpan = (maxX - minX).takeIf { it > 0L } ?: 1L
    Canvas(modifier = modifier) {
        val pad = 6.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        val path = Path()
        points.indices.forEach { i ->
            val x = pad + (days[i] - minX).toFloat() / xSpan * w
            val y = pad + (1f - ((points[i].weightKg - minW) / span).toFloat()) * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}
