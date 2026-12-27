package com.dirac.mactrack.ui.feature.foodsearch

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import com.dirac.mactrack.ui.common.TrackerPanel
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.data.food.foodEmoji
import com.dirac.mactrack.data.food.LabelNote
import com.dirac.mactrack.data.food.withFavoriteUnits
import com.dirac.mactrack.ui.theme.ThemeViewModel
import com.dirac.mactrack.ui.theme.ProteinColor
import com.dirac.mactrack.ui.theme.CarbColor
import com.dirac.mactrack.ui.theme.FatColor
import com.dirac.mactrack.ui.theme.CalorieColor
import com.dirac.mactrack.ui.common.BackBar
import com.dirac.mactrack.ui.common.NutrientRing
import com.dirac.mactrack.ui.common.NumberPad
import com.dirac.mactrack.ui.common.PadAction
import com.dirac.mactrack.ui.common.PortionPadState
import com.dirac.mactrack.ui.common.displayPortionAmount
import com.dirac.mactrack.ui.common.logDestinationLabel
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.roundToInt

private val gramWeight = Regex("""(\d+(?:[.,]\d+)?)\s*(?:g|gr|grams?)\b""", RegexOption.IGNORE_CASE)

// Keep the stored unit key intact. Branded labels may already include the serving weight.
internal fun servingDisplayLabel(label: String, grams: Double?): String {
    if (grams == null || grams <= 0.0 || label == "g" || label == "ml") return label
    val hasWeight = gramWeight.findAll(label).any {
        it.groupValues[1].replace(',', '.').toDoubleOrNull() == grams
    }
    return if (hasWeight) label else "$label (${grams.roundToInt()} g)"
}

@Composable
fun FoodDetailScreen(
    source: String,
    id: String,
    onLogged: () -> Unit,
    onAdded: () -> Unit = onLogged,
    onBack: () -> Unit = {},
    onScanAgain: () -> Unit = {},
    onCreateFoodWithBarcode: (String) -> Unit = {},
    onEditFood: (String) -> Unit = {},
    targetHour: Int? = null,
    modifier: Modifier = Modifier
) {
    val viewModel: FoodDetailViewModel = viewModel(factory = FoodDetailViewModel.Factory)
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val detail by viewModel.detail.collectAsState()
    val favoriteUnits by themeViewModel.favoriteUnits.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val lookupFailed by viewModel.lookupFailed.collectAsState()
    val goal by viewModel.goal.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val today by viewModel.today.collectAsState()
    val dayEntries by viewModel.dayEntries.collectAsState()

    LaunchedEffect(source, id) { viewModel.load(source, id) }

    // Pull the user's pinned serving units to the front of this food's unit list (favourites feature).
    // Memoised so `d` stays referentially stable, keeping the amount/unit selection state below intact.
    val d = remember(detail, favoriteUnits) { detail?.withFavoriteUnits(favoriteUnits) }
    if (d == null || d.units.isEmpty()) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            when {
                !loaded -> Text("Loading…")
                source == "recipe" -> AlertDialog(
                    onDismissRequest = onBack,
                    title = { Text("Recipe unavailable") },
                    text = { Text("Check the ingredients in Kitchen before logging this recipe.") },
                    confirmButton = { TextButton(onClick = onBack) { Text("Back") } }
                )
                source == "branded" -> BarcodeLookupDialog(
                    barcode = id,
                    lookupFailed = lookupFailed,
                    onRetry = { viewModel.load(source, id) },
                    onCreateFood = { onCreateFoodWithBarcode(id) },
                    onScanAgain = onScanAgain,
                    onDismiss = onBack
                )
                else -> Text("Couldn't find that food.")
            }
        }
        return
    }

    var menuOpen by remember { mutableStateOf(false) }
    val pad = rememberSaveable(source, id, saver = PortionPadState.Saver) { PortionPadState(d.defaultAmount) }
    var unitLabel by rememberSaveable(source, id) { mutableStateOf(d.defaultUnitLabel) }
    var padOpen by rememberSaveable(source, id) { mutableStateOf(true) }

    val unit = d.units.find { it.label == unitLabel } ?: d.units.first()
    val amount = pad.amountFor(unit)
    val s = unit.per * (amount ?: 0.0)

    val pC = unit.per.protein * 4; val fC = unit.per.fat * 9; val cC = unit.per.carb * 4
    val tot = (pC + fC + cC).let { if (it <= 0.0) 1.0 else it }

    // What is left of the selected day's goal, before this food gets logged. null = no goal saved yet.
    val totalCal = dayEntries.sumOf { it.calories }
    val totalP = dayEntries.sumOf { it.proteinG }
    val totalC = dayEntries.sumOf { it.carbG }
    val totalF = dayEntries.sumOf { it.fatG }
    val remCal = goal?.let { (it.calorieGoal - totalCal).coerceAtLeast(0.0) }
    val remP = goal?.let { (it.proteinGoalG - totalP).coerceAtLeast(0.0) }
    val remC = goal?.let { (it.carbGoalG - totalC).coerceAtLeast(0.0) }
    val remF = goal?.let { (it.fatGoalG - totalF).coerceAtLeast(0.0) }

    fun doLog() {
        val amt = amount ?: return
        val now = LocalTime.now()
        viewModel.log(amt, unit, targetHour?.times(60) ?: (now.hour * 60 + now.minute), pad.keepExactQuantity, onLogged)
    }
    fun doAdd() {
        val amt = amount ?: return
        viewModel.addToCart(amt, unit, pad.keepExactQuantity)
        onAdded()
    }
    fun doDone() {
        val amt = amount ?: return
        viewModel.updateEntry(amt, unit, pad.keepExactQuantity, onLogged)
    }
    val isEntry = source == "entry"

    fun labelWithWeight(label: String): String {
        val g = d.units.find { it.label == label }?.grams
        return servingDisplayLabel(label, g)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            BackBar(
                "${foodEmoji(d.name)}  ${d.name}",
                onBack,
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
                // An entry that is already logged keeps its own day and time, so there is nothing to show.
                subtitle = if (isEntry) null else logDestinationLabel(selectedDate, targetHour, today),
                actions = {
                    // A food can be duplicated into an editable custom copy (near-match labels, or to
                    // tweak an AI-logged item). Recipes are excluded here -- duplicating a recipe into
                    // the recipe editor is a separate action. Your own custom food also gets a plain Edit.
                    if (source != "recipe") {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Duplicate & edit") },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.duplicateAsFood { newId -> onEditFood(newId) }
                                    }
                                )
                                if (source == "custom") {
                                    DropdownMenuItem(
                                        text = { Text("Edit") },
                                        onClick = { menuOpen = false; onEditFood(id) }
                                    )
                                }
                            }
                        }
                    }
                }
            )

            // scrollable content
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TrackerPanel(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (d.labelNote == LabelNote.NoCalories) "—" else "${s.kcal.roundToInt()}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("Calories", style = MaterialTheme.typography.labelSmall)
                        }
                        ShareRing("Protein", (pC / tot * 100).roundToInt(), s.protein, ProteinColor)
                        ShareRing("Carbs", (cC / tot * 100).roundToInt(), s.carb, CarbColor)
                        ShareRing("Fat", (fC / tot * 100).roundToInt(), s.fat, FatColor)
                    }
                }

                d.labelNote?.let { LabelNoteCard(it) }

                ContributionCard(
                    title = if (isEntry) "Contribution to Daily Goal" else "Contribution to Remaining Daily Macros",
                    protein = s.protein, carb = s.carb, fat = s.fat, calories = s.kcal,
                    remProtein = if (isEntry) goal?.proteinGoalG else remP,
                    remCarb = if (isEntry) goal?.carbGoalG else remC,
                    remFat = if (isEntry) goal?.fatGoalG else remF,
                    remCalories = if (isEntry) goal?.calorieGoal else remCal
                )

                HorizontalDivider()

                Text("Nutrition (this serving)", style = MaterialTheme.typography.titleSmall)
                MicroRow("Fiber", s.fiber, "g")
                MicroRow("Sugar", s.sugar, "g")
                MicroRow("Saturated fat", s.satFat, "g")
                MicroRow("Sodium", s.sodium, "mg")
                MicroRow("Potassium", s.potassium, "mg")
                MicroRow("Cholesterol", s.cholesterol, "mg")
                MicroRow("Caffeine", s.caffeine, "mg")
            }

            // docked bottom bar
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable { padOpen = true; pad.replaceNextInput() }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            val displayed = if (pad.isTarget) amount?.let(::displayPortionAmount) ?: "—" else pad.value.ifEmpty { "0" }
                            Text(displayed, fontWeight = FontWeight.Bold)
                            Text(labelWithWeight(unitLabel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (isEntry) {
                        Button(onClick = { doDone() }, enabled = amount != null) { Text("Done") }
                    } else {
                        OutlinedButton(onClick = { doLog() }, enabled = amount != null) { Text("Log") }
                        Button(onClick = { doAdd() }, enabled = amount != null) { Text("Add") }
                    }
                }
            }
        }

        // number pad popup + dismiss scrim
        if (padOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { padOpen = false }
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp
            ) {
                NumberPad(
                    value = pad.value,
                    onValueChange = pad::changeValue,
                    replaceOnInput = pad.replaceOnInput,
                    entryMode = pad.mode,
                    onEntryModeSelect = pad::selectMode,
                    servingPreview = pad.servingPreview(unit),
                    units = d.units.map { it.label },
                    selectedUnit = unitLabel,
                    onUnitSelect = { unitLabel = it },
                    unitDisplay = { labelWithWeight(it) },
                    actions = if (isEntry) listOf(
                        PadAction("Done", primary = true, onClick = { doDone() }, enabled = amount != null)
                    ) else listOf(
                        PadAction("Log", onClick = { doLog() }, enabled = amount != null),
                        PadAction("Add", primary = true, onClick = { doAdd() }, enabled = amount != null)
                    ),
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp)
                )
            }
        }
    }
}

// A barcode with no food to show: either Open Food Facts doesn't have it, or it couldn't be asked.
@Composable
internal fun BarcodeLookupDialog(
    barcode: String,
    lookupFailed: Boolean,
    onRetry: () -> Unit,
    onCreateFood: () -> Unit,
    onScanAgain: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (lookupFailed) "Couldn't reach Open Food Facts" else "Barcode not recognized") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (lookupFailed) "Check your connection and try again. This food may already be listed there."
                    else "We couldn't find this barcode in Open Food Facts. Scan again, or create a food with this barcode."
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(barcode, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Barcode", barcode))) }
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy barcode")
                    }
                }
            }
        },
        confirmButton = {
            if (lookupFailed) Button(onClick = onRetry) { Text("Try again") }
            else TextButton(onClick = onCreateFood) { Text("Create food") }
        },
        dismissButton = {
            if (lookupFailed) TextButton(onClick = onCreateFood) { Text("Create food") }
            else TextButton(onClick = onScanAgain) { Text("Scan again") }
        }
    )
}

// A neutral hint about the source data. It never blocks logging.
@Composable
internal fun LabelNoteCard(note: LabelNote) {
    TrackerPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when (note) {
                    LabelNote.CaloriesDisagree -> "Check the label"
                    LabelNote.NoCalories -> "No calories listed"
                },
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                when (note) {
                    LabelNote.CaloriesDisagree -> "The listed calories don't match the protein, carbs and fat."
                    LabelNote.NoCalories -> "Open Food Facts has no calories for this food, so it will be logged as 0."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ContributionCard(
    title: String,
    protein: Double,
    carb: Double,
    fat: Double,
    calories: Double,
    remProtein: Double?,
    remCarb: Double?,
    remFat: Double?,
    remCalories: Double?
) {
    TrackerPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ContribColumn("P", protein, remProtein, ProteinColor, Modifier.weight(1f))
                ContribColumn("C", carb, remCarb, CarbColor, Modifier.weight(1f))
                ContribColumn("F", fat, remFat, FatColor, Modifier.weight(1f))
                ContribColumn("Cal", calories, remCalories, CalorieColor, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ContribColumn(
    label: String,
    value: Double,
    remaining: Double?,
    color: Color,
    modifier: Modifier = Modifier
) {
    val hasGoal = remaining != null
    val target = remaining ?: 0.0
    val pct = when {
        !hasGoal -> 0
        target <= 0.0 -> 100
        else -> (value / target * 100).roundToInt()
    }
    val fill = when {
        !hasGoal -> 0f
        target <= 0.0 -> 1f
        else -> (value / target).coerceIn(0.0, 1.0).toFloat()
    }
    val caption = if (hasGoal) "$pct% › ${target.roundToInt()}" else "no goal"
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$label ${value.roundToInt()}",
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color.copy(alpha = 0.24f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fill)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
        Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ShareRing(label: String, pct: Int, grams: Double, color: Color) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
            NutrientRing(
                fraction = pct / 100f, color = color, trackColor = track, strokePx = 14f,
                modifier = Modifier.fillMaxSize()
            )
            Text("$pct%", style = MaterialTheme.typography.labelSmall)
        }
        Text("${grams.roundToInt()}", style = MaterialTheme.typography.titleSmall)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MicroRow(label: String, value: Double, unit: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text("${value.roundToInt()} $unit", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
