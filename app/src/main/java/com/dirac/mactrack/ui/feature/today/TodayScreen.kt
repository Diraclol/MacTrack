package com.dirac.mactrack.ui.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import com.dirac.mactrack.ui.common.NutrientRing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.dirac.mactrack.ui.common.FoodRowContent
import com.dirac.mactrack.ui.common.MacroPill
import com.dirac.mactrack.ui.common.NutrientTile
import com.dirac.mactrack.ui.common.NutrientTileData
import com.dirac.mactrack.ui.theme.Spacing
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.food.foodEmoji
import com.dirac.mactrack.data.food.mealEntryDetail
import com.dirac.mactrack.data.food.withFavoriteUnits
import com.dirac.mactrack.ui.common.NumberPad
import com.dirac.mactrack.ui.common.FoodThumbnail
import com.dirac.mactrack.ui.common.PadAction
import com.dirac.mactrack.ui.common.PortionPadState
import com.dirac.mactrack.ui.common.displayPortionAmount
import com.dirac.mactrack.ui.theme.ProteinColor
import com.dirac.mactrack.ui.theme.CarbColor
import com.dirac.mactrack.ui.theme.FatColor
import com.dirac.mactrack.ui.theme.CalorieColor
import com.dirac.mactrack.ui.theme.SodiumColor
import com.dirac.mactrack.ui.theme.PotassiumColor
import com.dirac.mactrack.ui.theme.FiberColor
import com.dirac.mactrack.ui.theme.CaffeineColor
import com.dirac.mactrack.ui.theme.FoodLayoutSettings
import com.dirac.mactrack.ui.theme.ThemeViewModel
import com.dirac.mactrack.ui.theme.WeekStart
import com.dirac.mactrack.ui.theme.FoodLogTotalsMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import com.dirac.mactrack.ui.common.NutrientTargets
import com.dirac.mactrack.ui.common.hourLabel
import com.dirac.mactrack.ui.common.oneDecimal

// How a logged portion reads. If the unit label leads with a number (e.g. "15ml", "1 slice"),
// multiply that number by the amount and keep the rest: 2 x "15ml" -> "30ml", 2 x "1 slice" ->
// "2 slice". Otherwise fall back to "amount label" (e.g. "2 serving", "150 g").
private fun displayQuantity(amount: Double, label: String): String {
    val m = Regex("""^(\d+(?:\.\d+)?)(.*)$""").find(label.trim())
    val base = m?.groupValues?.get(1)?.toDoubleOrNull()
    return if (m != null && base != null) displayPortionAmount(base * amount) + m.groupValues[2]
    else "${displayPortionAmount(amount)} $label"
}

private enum class BatchAction(val label: String) { Move("Move"), Paste("Paste"), Remove("Remove") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onOpenSearch: () -> Unit,
    onOpenSearchAtHour: (Int) -> Unit,
    onOpenEntry: (String) -> Unit,
    onEditRecipe: (String) -> Unit = {},
    onRepairMeal: (String) -> Unit = {},
    onOpenNutrient: (String) -> Unit = {},
    onScanBarcode: () -> Unit = {},
    onOpenAiPhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val viewModel: MealLogViewModel = viewModel(factory = MealLogViewModel.Factory)
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
    val entries by viewModel.todayEntries.collectAsState()
    val goal by viewModel.goal.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val today by viewModel.today.collectAsState()
    val nutrientOrder by themeViewModel.nutrientOrder.collectAsState()
    val favoriteUnits by themeViewModel.favoriteUnits.collectAsState()
    val showEmptyHours by themeViewModel.showEmptyLogHours.collectAsState()
    val showNutrients by themeViewModel.showLogNutrients.collectAsState()
    val foodLayout by themeViewModel.foodLayout.collectAsState()
    val copiedEntries by viewModel.copiedEntries.collectAsState()
    val recipeIds by viewModel.recipeIds.collectAsState()
    val batchInProgress by viewModel.batchInProgress.collectAsState()
    val recurring by viewModel.recurring.collectAsState()
    var selectedIds by remember(selectedDate) { mutableStateOf<Set<String>?>(null) }
    val selection = selectedIds
    val selectedEntries = entries.filter { it.id in selection.orEmpty() && it.date == selectedDate.toString() }
    var batchAction by remember { mutableStateOf<BatchAction?>(null) }
    var pendingCopy by remember { mutableStateOf<FoodLogCopySource?>(null) }
    var batchFailed by remember { mutableStateOf(false) }

    val notice by viewModel.notice.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    // A newer notice restarts this, which takes the older snackbar (and its Undo) off the screen.
    LaunchedEffect(notice) {
        val shown = notice ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = shown.message,
            actionLabel = if (shown.undo != null) "Undo" else null,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo(shown) else viewModel.dismissNotice(shown)
    }

    fun finishBatch(success: Boolean) {
        if (success) selectedIds = null else batchFailed = true
    }

    BackHandler(enabled = selection != null && batchAction == null) {
        if (!batchInProgress) selectedIds = null
    }

    val totalCal = remember(entries) { entries.sumOf { it.calories } }
    val totalP = remember(entries) { entries.sumOf { it.proteinG } }
    val totalF = remember(entries) { entries.sumOf { it.fatG } }
    val totalC = remember(entries) { entries.sumOf { it.carbG } }
    val totalSodium = remember(entries) { entries.sumOf { it.sodiumMg } }
    val totalPotassium = remember(entries) { entries.sumOf { it.potassiumMg } }
    val totalFiber = remember(entries) { entries.sumOf { it.fiberG } }
    val totalCaffeine = remember(entries) { entries.sumOf { it.caffeineMg } }

    val byHour = remember(entries) { entries.groupBy { it.timeMinutes / 60 }.toSortedMap() }
    val recurringByHour = remember(recurring, selectedDate) {
        recurring.filter { it.date == selectedDate }.groupBy { it.hour }
    }
    val visibleHours: Set<Int> = remember(byHour, recurringByHour, showEmptyHours) {
        if (showEmptyHours) (0..23).toSet() else (byHour.keys + recurringByHour.keys).toSortedSet()
    }

    var editingId by rememberSaveable(selectedDate) { mutableStateOf<String?>(null) }
    val weekStart by themeViewModel.weekStart.collectAsState()
    // Not rememberPagerState: that restores its old page on return, undoing a change made in More.
    val totalsPager = remember {
        PagerState(currentPage = themeViewModel.foodLogTotalsMode.value.ordinal) { FoodLogTotalsMode.entries.size }
    }
    LaunchedEffect(totalsPager, themeViewModel) {
        snapshotFlow { totalsPager.settledPage }.collect { page ->
            themeViewModel.setFoodLogTotalsMode(FoodLogTotalsMode.entries[page])
        }
    }
    var headerExpanded by rememberSaveable { mutableStateOf(true) }

    // Root-space vertical center of each hour header, so a long-press-dragged food row can resolve
    // which hour block it was dropped into (see FoodCard's drag). Keyed by hour.
    val headerCenterY = remember { mutableStateMapOf<Int, Float>() }
    LaunchedEffect(visibleHours) {
        headerCenterY.keys.toList().filter { it !in visibleHours }.forEach { headerCenterY.remove(it) }
    }
    // Given a dragged row's center Y (root coords), the hour block it falls in: the block whose header
    // sits just above it; above every header falls to the earliest block.
    val resolveHourAt: (Float) -> Int? = resolve@{ y ->
        val headers = headerCenterY.entries.filter { it.key in visibleHours }
        (headers.filter { it.value <= y }.maxByOrNull { it.value } ?: headers.minByOrNull { it.value })?.key
    }

    Column(modifier = modifier.fillMaxSize().padding(Spacing.lg)) {
        DayNavigator(
            selected = selectedDate,
            today = today,
            expanded = headerExpanded,
            weekStart = weekStart,
            weekProgress = viewModel::weekCalorieProgress,
            onPrev = { viewModel.shiftDay(-1) },
            onNext = { viewModel.shiftDay(1) },
            onSelect = { viewModel.selectDate(it) },
            onToday = { viewModel.goToToday() },
            menu = {
                DayMenu(enabled = byHour.isNotEmpty() && selection == null && !batchInProgress) {
                    pendingCopy = copySource(entries, selectedDate, hour = null)
                }
            }
        )

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.md)
        ) {
            val toggleHeader = {
                // Settle a swipe still in progress, so collapsing never drops the mode being swiped to.
                if (headerExpanded) totalsPager.requestScrollToPage(totalsPager.targetPage)
                headerExpanded = !headerExpanded
            }
            if (headerExpanded) Box {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalPager(
                        state = totalsPager,
                        modifier = Modifier.fillMaxWidth().testTag("foodLogTotalsPager")
                    ) { page ->
                        val mode = FoodLogTotalsMode.entries[page]
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = Spacing.lg, vertical = Spacing.large),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (mode == FoodLogTotalsMode.Rings) {
                                TotalRing(Modifier.weight(1f), "Cal", totalCal, goal?.calorieGoal ?: 0.0, CalorieColor)
                                TotalRing(Modifier.weight(1f), "P", totalP, goal?.proteinGoalG ?: 0.0, ProteinColor)
                                TotalRing(Modifier.weight(1f), "C", totalC, goal?.carbGoalG ?: 0.0, CarbColor)
                                TotalRing(Modifier.weight(1f), "F", totalF, goal?.fatGoalG ?: 0.0, FatColor)
                            } else {
                                val totalMode = mode == FoodLogTotalsMode.Logged
                                TotalStat(Modifier.weight(1f), "Cal", totalCal, goal?.calorieGoal ?: 0.0, CalorieColor, totalMode)
                                TotalStat(Modifier.weight(1f), "P", totalP, goal?.proteinGoalG ?: 0.0, ProteinColor, totalMode)
                                TotalStat(Modifier.weight(1f), "C", totalC, goal?.carbGoalG ?: 0.0, CarbColor, totalMode)
                                TotalStat(Modifier.weight(1f), "F", totalF, goal?.fatGoalG ?: 0.0, FatColor, totalMode)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.padding(bottom = Spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                    ) {
                        repeat(FoodLogTotalsMode.entries.size) { page ->
                            val color = if (page == totalsPager.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            Box(Modifier.size(6.dp).background(color, CircleShape))
                        }
                    }
                }
                HeaderToggle(expanded = true, onClick = toggleHeader, modifier = Modifier.align(Alignment.BottomEnd))
            } else CompactTotals(
                mode = FoodLogTotalsMode.entries[totalsPager.currentPage],
                totals = listOf(
                    CompactTotal("Cal", "calories", totalCal, goal?.calorieGoal ?: 0.0),
                    CompactTotal("P", "grams protein", totalP, goal?.proteinGoalG ?: 0.0),
                    CompactTotal("C", "grams carbs", totalC, goal?.carbGoalG ?: 0.0),
                    CompactTotal("F", "grams fat", totalF, goal?.fatGoalG ?: 0.0)
                ),
                onExpand = toggleHeader
            )
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // Always present, even when empty: the list holds its place by the first item, so without
            // this an earlier hour (another day, or a moved food) would appear above the screen.
            item(key = "top") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (showNutrients) NutrientBox(
                        sodiumMg = totalSodium,
                        potassiumMg = totalPotassium,
                        fiberG = totalFiber,
                        caffeineMg = totalCaffeine,
                        order = nutrientOrder,
                        onReorder = { themeViewModel.setNutrientOrder(it) },
                        onOpenNutrient = onOpenNutrient
                    )
                    if (byHour.isEmpty()) Text(
                        if (showEmptyHours) "No food logged. Tap + beside an hour to add food."
                        else "No food logged. Search below to add some.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            visibleHours.forEach { hour ->
                val hourEntries = byHour[hour].orEmpty()
                val hourCal = hourEntries.sumOf { it.calories }
                val hourP = hourEntries.sumOf { it.proteinG }
                val hourC = hourEntries.sumOf { it.carbG }
                val hourF = hourEntries.sumOf { it.fatG }
                item(key = "hour-$hour") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { headerCenterY[hour] = it.positionInRoot().y + it.size.height / 2f },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HourLabel(
                            hour = hour,
                            hasEntries = hourEntries.isNotEmpty(),
                            enabled = selection == null && !batchInProgress,
                            onCopy = { pendingCopy = copySource(entries, selectedDate, hour) }
                        )
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            if (hourEntries.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MacroPill("${hourP.roundToInt()}P", ProteinColor)
                                    MacroPill("${hourC.roundToInt()}C", CarbColor)
                                    MacroPill("${hourF.roundToInt()}F", FatColor)
                                    MacroPill("${hourCal.roundToInt()}", CalorieColor, Icons.Filled.LocalFireDepartment)
                                }
                            }
                        }
                        IconButton(onClick = { onOpenSearchAtHour(hour) }, enabled = selection == null && !batchInProgress) {
                            Icon(Icons.Filled.Add, contentDescription = "Add food at ${hourLabel(hour)}")
                        }
                    }
                }
                items(items = hourEntries, key = { it.id }) { entry ->
                    if (selection != null) {
                        SelectableFoodCard(
                            entry = entry,
                            foodLayout = foodLayout,
                            isSelected = entry.id in selection,
                            enabled = !batchInProgress,
                            onToggle = {
                                selectedIds = if (entry.id in selection) selection - entry.id else selection + entry.id
                            }
                        )
                    } else FoodCard(
                        entry = entry,
                        foodLayout = foodLayout,
                        onClick = { editingId = entry.id },
                        onDelete = { viewModel.deleteEntry(entry) },
                        onMove = { targetHour -> viewModel.moveEntryToHour(entry, targetHour) },
                        otherHours = visibleHours - hour,
                        resolveHourAt = resolveHourAt
                    )
                }
                items(items = recurringByHour[hour].orEmpty(), key = { "recurring-${it.ruleId}" }) { suggestion ->
                    RecurringSuggestionCard(
                        suggestion = suggestion,
                        enabled = selection == null && !batchInProgress,
                        onLog = { viewModel.logRecurring(suggestion, ::finishBatch) },
                        onSkip = { viewModel.skipRecurring(suggestion, ::finishBatch) },
                        onRepair = { onRepairMeal(suggestion.mealId) }
                    )
                }
            }
        }

        // Between the list and the controls below it, so neither they nor the bottom nav can cover it.
        SnackbarHost(snackbar)

        if (selection != null) {
            FoodLogSelectionBar(
                count = selectedEntries.size,
                busy = batchInProgress,
                onCopy = {
                    viewModel.copyEntries(selectedEntries)
                    selectedIds = null
                },
                onMove = { batchAction = BatchAction.Move },
                onRemove = { batchAction = BatchAction.Remove },
                onCancel = { selectedIds = null }
            )
        } else {
            if (copiedEntries.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${copiedEntries.size} copied", modifier = Modifier.weight(1f))
                    TextButton(onClick = { batchAction = BatchAction.Paste }, enabled = !batchInProgress) {
                        Text("Paste")
                    }
                    TextButton(onClick = { viewModel.copyEntries(emptyList()) }, enabled = !batchInProgress) {
                        Text("Clear")
                    }
                }
            }
            FoodLogSearchDock(
                onOpenSearch = onOpenSearch,
                onScanBarcode = onScanBarcode,
                onOpenAiPhoto = onOpenAiPhoto,
                canSelect = entries.isNotEmpty() && !batchInProgress,
                onSelect = { selectedIds = emptySet() }
            )
        }
    }

    val action = batchAction
    if (action == BatchAction.Remove) {
        AlertDialog(
            onDismissRequest = { batchAction = null },
            title = { Text("Remove selected entries?") },
            text = { Text("${selectedEntries.size} selected entries will be removed from the log.") },
            confirmButton = {
                TextButton(enabled = selectedEntries.isNotEmpty(), onClick = {
                    batchAction = null
                    viewModel.removeEntries(selectedEntries, ::finishBatch)
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { batchAction = null }) { Text("Cancel") } }
        )
    } else if (action != null) {
        FoodLogDestinationDialog(
            action = action.label,
            initialDate = selectedDate,
            now = viewModel::currentSlot,
            onDismiss = { batchAction = null },
            onConfirm = { date, hour ->
                batchAction = null
                if (action == BatchAction.Paste) viewModel.pasteEntries(date, hour, ::finishBatch)
                else viewModel.moveEntries(selectedEntries, date, hour, ::finishBatch)
            }
        )
    }
    pendingCopy?.takeIf { it.entries.isNotEmpty() }?.let { source ->
        FoodLogCopyDialog(
            source = source,
            onDismiss = { pendingCopy = null },
            onConfirm = { date ->
                pendingCopy = null
                viewModel.copyToDate(source, date, ::finishBatch)
            }
        )
    }
    if (batchFailed) {
        AlertDialog(
            onDismissRequest = { batchFailed = false },
            title = { Text("Couldn’t update the food log") },
            confirmButton = { TextButton(onClick = { batchFailed = false }) { Text("OK") } }
        )
    }

    val e = entries.firstOrNull { it.id == editingId && it.date == selectedDate.toString() }
    if (e != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val editDetail by viewModel.editDetail.collectAsState()
        // Synchronous snapshot (the single logged unit) shown until the full portion list loads.
        val snapshotDetail = remember(e) { mealEntryDetail(e) }
        val baseDetail = editDetail ?: snapshotDetail
        // Pinned serving units first (favourites feature). The snapshot has no gram basis, so it is
        // unchanged until the full detail loads and real portions arrive.
        val detail = remember(baseDetail, favoriteUnits) { baseDetail.withFavoriteUnits(favoriteUnits) }
        val pad = rememberSaveable(e.id, saver = PortionPadState.Saver) { PortionPadState(e.amount) }
        var selectedUnit by rememberSaveable(e.id) { mutableStateOf(e.unitLabel ?: e.unit) }
        LaunchedEffect(e) { viewModel.loadEditDetail(e) }
        ModalBottomSheet(
            onDismissRequest = { editingId = null; viewModel.clearEditDetail() },
            sheetState = sheetState
        ) {
            Text(
                e.foodName,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)
            )
            editableRecipeId(e, recipeIds)?.let { recipeId ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Editing the recipe changes future logs only. Past entries stay the same.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        editingId = null
                        viewModel.clearEditDetail()
                        onEditRecipe(recipeId)
                    }) { Text("Edit recipe") }
                }
            }
            // Live totals: recompute as the amount or unit changes, and show the chosen unit
            // (not grams). unit.per is per one of the selected unit; amount is how many.
            val liveUnit = detail.units.find { it.label == selectedUnit } ?: detail.units.firstOrNull()
            val liveAmt = liveUnit?.let(pad::amountFor)
            val live = if (liveUnit != null && liveAmt != null) liveUnit.per * liveAmt else null
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                ) {
                    MacroPill("${(live?.protein ?: 0.0).roundToInt()}P", ProteinColor)
                    MacroPill("${(live?.carb ?: 0.0).roundToInt()}C", CarbColor)
                    MacroPill("${(live?.fat ?: 0.0).roundToInt()}F", FatColor)
                }
                MacroPill(
                    "${(live?.kcal ?: 0.0).roundToInt()}",
                    CalorieColor,
                    Icons.Filled.LocalFireDepartment
                )
            }
            NumberPad(
                value = pad.value,
                onValueChange = pad::changeValue,
                replaceOnInput = pad.replaceOnInput,
                entryMode = pad.mode,
                onEntryModeSelect = pad::selectMode,
                servingPreview = liveUnit?.let(pad::servingPreview),
                units = detail.units.map { it.label },
                selectedUnit = selectedUnit,
                onUnitSelect = { selectedUnit = it },
                actions = listOf(
                    PadAction("Details", onClick = {
                        editingId = null
                        viewModel.clearEditDetail()
                        onOpenEntry(e.id)
                    }),
                    PadAction("Done", primary = true, enabled = liveAmt != null, onClick = {
                        if (liveAmt != null) viewModel.updateEntry(e, liveAmt, liveUnit, pad.keepExactQuantity)
                        editingId = null
                        viewModel.clearEditDetail()
                    })
                ),
                modifier = Modifier.padding(bottom = Spacing.xl)
            )
        }
    }
}

@Composable
private fun FoodLogSearchDock(
    onOpenSearch: () -> Unit,
    onScanBarcode: () -> Unit,
    onOpenAiPhoto: (() -> Unit)?,
    canSelect: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        onClick = onOpenSearch,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.large),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Search for a food",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onSelect, enabled = canSelect) {
                Icon(Icons.Filled.Checklist, contentDescription = "Select entries")
            }
            if (onOpenAiPhoto != null) {
                IconButton(onClick = onOpenAiPhoto) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Choose food photo for AI")
                }
            }
            IconButton(onClick = onScanBarcode) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan a barcode", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TotalStat(modifier: Modifier, label: String, consumed: Double, goal: Double, color: Color, totalMode: Boolean) {
    val has = goal > 0.0
    val left = (goal - consumed).roundToInt()
    // Number and its word share one line, e.g. "2654 left" / "2654 eaten" / "2654/3000".
    val line = when {
        !has -> "${consumed.roundToInt()} eaten"
        totalMode -> "${consumed.roundToInt()}/${goal.roundToInt()}"
        else -> "$left left"
    }
    // Bar scaled so the goal sits at 80% of the width; a perpendicular tick marks the goal, and the
    // fill runs past it with a neutral colour once you're over.
    val scaleMax = if (has) goal * 1.25 else 1.0
    val fillFrac = if (has) (consumed / scaleMax).coerceIn(0.0, 1.0).toFloat() else 0f
    val over = has && consumed > goal
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(line, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(fillFrac).fillMaxHeight().clip(RoundedCornerShape(3.dp))
                    .background(if (over) com.dirac.mactrack.ui.theme.OverGoalColor else color)
            )
            if (has) {
                Box(
                    modifier = Modifier.offset(x = maxWidth * 0.8f).width(2.dp).fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
        }
    }
}

private data class CompactTotal(val label: String, val spokenUnit: String, val consumed: Double, val goal: Double)

// One-line totals for the collapsed header. Same numbers as the expanded page for this mode.
@Composable
private fun CompactTotals(mode: FoodLogTotalsMode, totals: List<CompactTotal>, onExpand: () -> Unit) {
    val hasGoal = totals.any { it.goal > 0.0 }
    val title = if (hasGoal && mode != FoodLogTotalsMode.Rings) mode.label else "Eaten"
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(start = Spacing.lg, top = Spacing.sm, bottom = Spacing.sm)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                totals.forEach { total ->
                    val consumed = total.consumed.roundToInt()
                    val goal = total.goal.roundToInt()
                    val left = (total.goal - total.consumed).roundToInt()
                    val (value, spoken) = when {
                        mode == FoodLogTotalsMode.Rings -> "$consumed" to "$consumed ${total.spokenUnit} eaten"
                        // Only call it out when the other totals do have goals and the title says otherwise.
                        total.goal <= 0.0 -> (if (hasGoal) "$consumed eaten" else "$consumed") to
                            "$consumed ${total.spokenUnit} eaten"
                        mode == FoodLogTotalsMode.Logged -> "$consumed/$goal" to "$consumed of $goal ${total.spokenUnit}"
                        else -> "$left" to "$left ${total.spokenUnit} left"
                    }
                    Row(
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Text(
                            total.label,
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            value,
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        HeaderToggle(expanded = false, onClick = onExpand)
    }
}

@Composable
private fun HeaderToggle(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
    ) {
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "Collapse header" else "Expand header",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            // Expanded, the button overlaps the totals: sit low, beside the page dots, clear of the bars.
            modifier = if (expanded) Modifier.padding(top = 20.dp).size(20.dp) else Modifier
        )
    }
}

// The rings view of the totals (cycled to by swiping the totals row): one circular progress ring per
// macro toward its goal, using a neutral over-goal colour, with the consumed value in the center.
@Composable
private fun TotalRing(modifier: Modifier, label: String, consumed: Double, goal: Double, color: Color) {
    val has = goal > 0.0
    val frac = if (has) (consumed / goal).coerceIn(0.0, 1.0).toFloat() else 0f
    val over = has && consumed > goal
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ringColor = if (over) com.dirac.mactrack.ui.theme.OverGoalColor else color
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(58.dp)) {
            NutrientRing(
                fraction = frac, color = ringColor, trackColor = track,
                strokePx = with(LocalDensity.current) { 7.dp.toPx() },
                modifier = Modifier.fillMaxSize()
            )
            Text("${consumed.roundToInt()}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


// A row of compact micronutrient cards. Long-press a card and drag it left/right to reorder;
// the order persists (theme prefs). Each card shows a value + a mini bar vs a soft target.
@Composable
private fun NutrientBox(
    sodiumMg: Double,
    potassiumMg: Double,
    fiberG: Double,
    caffeineMg: Double,
    order: List<String>,
    onReorder: (List<String>) -> Unit,
    onOpenNutrient: (String) -> Unit
) {
    val data = mapOf(
        "sodium" to NutrientTileData("sodium", "Sodium", "${sodiumMg.roundToInt()} mg", (sodiumMg / NutrientTargets.SodiumMg).coerceIn(0.0, 1.0).toFloat(), SodiumColor),
        "potassium" to NutrientTileData("potassium", "Potassium", "${potassiumMg.roundToInt()} mg", (potassiumMg / NutrientTargets.PotassiumMg).coerceIn(0.0, 1.0).toFloat(), PotassiumColor),
        "fiber" to NutrientTileData("fiber", "Fiber", "${oneDecimal(fiberG)} g", (fiberG / NutrientTargets.FiberG).coerceIn(0.0, 1.0).toFloat(), FiberColor),
        "caffeine" to NutrientTileData("caffeine", "Caffeine", "${caffeineMg.roundToInt()} mg", (caffeineMg / NutrientTargets.CaffeineMg).coerceIn(0.0, 1.0).toFloat(), CaffeineColor)
    )
    // Sanitize the incoming order against known keys, then keep a local working copy for the
    // drag (swaps happen as the dragged card crosses a neighbour); persist on drag end.
    val safeOrder = order.filter { data.containsKey(it) } + data.keys.filter { it !in order }
    var working by remember(safeOrder) { mutableStateOf(safeOrder) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragDx by remember { mutableStateOf(0f) }

    val spacing = Spacing.sm
    val density = LocalDensity.current
    val leftStep = if (LocalLayoutDirection.current == LayoutDirection.Ltr) -1 else 1

    fun reorderTile(tileKey: String, step: Int): Boolean {
        val index = working.indexOf(tileKey)
        val target = index + step
        if (dragKey != null || index < 0 || target !in working.indices) return false
        working = working.toMutableList().apply { add(target, removeAt(index)) }
        onReorder(working)
        return true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val n = working.size
        // Center-to-center distance between adjacent equal-width cards.
        val stepPx = with(density) { ((maxWidth - spacing * (n - 1)) / n + spacing).toPx() }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            working.forEach { tileKey ->
                val d = data[tileKey] ?: return@forEach
                key(tileKey) {
                    val dragging = tileKey == dragKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .zIndex(if (dragging) 1f else 0f)
                            .offset { IntOffset(if (dragging) dragDx.roundToInt() else 0, 0) }
                            .pointerInput(tileKey) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragKey = tileKey; dragDx = 0f },
                                    onDragEnd = { dragKey = null; dragDx = 0f; onReorder(working) },
                                    onDragCancel = { dragKey = null; dragDx = 0f },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragDx += amount.x
                                        val idx = working.indexOf(tileKey)
                                        if (dragDx > stepPx / 2f && idx < working.size - 1) {
                                            working = working.toMutableList().also { it.add(idx + 1, it.removeAt(idx)) }
                                            dragDx -= stepPx
                                        } else if (dragDx < -stepPx / 2f && idx > 0) {
                                            working = working.toMutableList().also { it.add(idx - 1, it.removeAt(idx)) }
                                            dragDx += stepPx
                                        }
                                    }
                                )
                            }
                    ) {
                        val index = working.indexOf(d.key)
                        NutrientTile(
                            d,
                            modifier = Modifier.semantics {
                                customActions = buildList {
                                    if (index + leftStep in working.indices) {
                                        add(CustomAccessibilityAction("Move left") { reorderTile(d.key, leftStep) })
                                    }
                                    if (index - leftStep in working.indices) {
                                        add(CustomAccessibilityAction("Move right") { reorderTile(d.key, -leftStep) })
                                    }
                                }
                            },
                            onClick = { onOpenNutrient(d.key) }
                        )
                    }
                }
            }
        }
    }
}

private fun fullDate(d: LocalDate): String =
    "${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()}, " +
        "${d.month.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()} ${d.dayOfMonth}"

private fun relativeLabel(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    today.plusDays(1) -> "Tomorrow"
    else -> d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
}

// Date header: prev/next arrows around the day label (tap the label to jump back to today), the day's
// menu, and a week strip. Collapsed, the strip is gone and the date is short.
@Composable
private fun DayNavigator(
    selected: LocalDate,
    today: LocalDate,
    expanded: Boolean,
    weekStart: WeekStart,
    weekProgress: (LocalDate) -> Flow<Map<LocalDate, DayCalorieProgress>>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelect: (LocalDate) -> Unit,
    onToday: () -> Unit,
    menu: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
            }
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Go to today", onClick = onToday),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (expanded) {
                    Text(fullDate(selected), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(relativeLabel(selected, today), style = MaterialTheme.typography.headlineSmall)
                } else {
                    Text(
                        selected.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
            }
            menu()
        }
        // Keyed so a changed week start opens on the selected week, not on the old layout's saved page.
        if (expanded) key(weekStart) { DayStrip(selected, today, weekStart, weekProgress, onSelect) }
    }
}

// Week-block strip: pages a whole week at a time instead of a free scroll. The page holding
// the selected day is shown; swiping moves in one-week jumps.
@Composable
private fun DayStrip(
    selected: LocalDate,
    today: LocalDate,
    weekStart: WeekStart,
    weekProgress: (LocalDate) -> Flow<Map<LocalDate, DayCalorieProgress>>,
    onSelect: (LocalDate) -> Unit
) {
    val anchorWeek = weekStart.startOfWeek(today)
    val pageCount = 209            // ~2 years back and forward, in weeks
    val todayPage = 104
    val selectedWeek = weekStart.startOfWeek(selected)
    val selectedPage = remember(selectedWeek, anchorWeek) {
        (todayPage + java.time.temporal.ChronoUnit.WEEKS.between(anchorWeek, selectedWeek).toInt())
            .coerceIn(0, pageCount - 1)
    }
    val pagerState = rememberPagerState(initialPage = selectedPage) { pageCount }
    LaunchedEffect(selectedPage) {
        if (pagerState.currentPage != selectedPage) pagerState.animateScrollToPage(selectedPage)
    }
    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
        val firstDay = anchorWeek.plusWeeks((page - todayPage).toLong())
        val progress by remember(firstDay, weekProgress) { weekProgress(firstDay) }
            .collectAsState(initial = emptyMap())
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), modifier = Modifier.fillMaxWidth()) {
            (0L..6L).forEach { i ->
                val d = firstDay.plusDays(i)
                DayCell(d, d == selected, d == today, progress[d], Modifier.weight(1f)) { onSelect(d) }
            }
        }
    }
}

@Composable
private fun DayCell(
    d: LocalDate,
    isSel: Boolean,
    isToday: Boolean,
    progress: DayCalorieProgress?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val dateLabel = d.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))
    val shape = MaterialTheme.shapes.medium
    val skin = when {
        isSel -> Modifier.background(MaterialTheme.colorScheme.primaryContainer)
        isToday -> Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.primary, shape)
        else -> Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
    }
    Column(
        modifier = modifier
            .clip(shape)
            .then(skin)
            .semantics {
                selected = isSel
                contentDescription = dateLabel
                if (progress != null) {
                    val calories = "${progress.calories.roundToInt()} of ${progress.goal.roundToInt()} calories"
                    stateDescription = if (progress.nearGoal) "$calories, within 5% of goal" else calories
                }
            }
            .clickable { onClick() }
            .padding(vertical = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            val foreground = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            NutrientRing(
                fraction = progress?.fraction ?: 0f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                strokePx = with(LocalDensity.current) { 2.dp.toPx() },
                modifier = Modifier.size(28.dp)
            )
            Text(
                "${d.dayOfMonth}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = foreground
            )
            if (progress?.nearGoal == true) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.align(Alignment.TopEnd).size(10.dp)
                )
            }
        }
    }
}

// Swipe a row left to REVEAL a red delete panel and rest there; tap the trash to confirm the delete.
// Tapping the row while it's open just closes it; tapping while closed opens the entry. No auto-delete.
// Long-press and hold, then drag up/down to move the row into another hour block (resolveHourAt maps
// where you drop it to an hour; onMove snaps the entry to the top of that hour).
@Composable
private fun FoodCard(
    entry: MealEntry,
    foodLayout: FoodLayoutSettings,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    otherHours: Set<Int>,
    resolveHourAt: (Float) -> Int?
) {
    val currentResolveHourAt by rememberUpdatedState(resolveHourAt)
    val revealPx = with(LocalDensity.current) { 76.dp.toPx() }
    val offsetX = remember(entry.id) { Animatable(0f) }
    val dragY = remember(entry.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var dragging by remember(entry.id) { mutableStateOf(false) }
    // Resting position of the row in root coords, captured so the drop point can be resolved to an hour.
    var rowTopY by remember(entry.id) { mutableFloatStateOf(0f) }
    var rowH by remember(entry.id) { mutableIntStateOf(0) }
    val dragState = rememberDraggableState { delta ->
        scope.launch { offsetX.snapTo((offsetX.value + delta).coerceIn(-revealPx, 0f)) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowTopY = it.positionInRoot().y; rowH = it.size.height }
            .zIndex(if (dragging) 1f else 0f)
    ) {
        if (offsetX.value < 0f) {
            Box(
                modifier = Modifier.matchParentSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.CenterEnd
            ) {
                IconButton(
                    onClick = onDelete,
                    enabled = offsetX.value <= -revealPx / 2f,
                    modifier = Modifier.padding(end = Spacing.md)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete ${entry.foodName}",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), dragY.value.roundToInt()) }
                // Long-press to pick the row up, then drag up/down to another hour block.
                .pointerInput(entry.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { dragging = true },
                        onDrag = { change, amount ->
                            change.consume()
                            scope.launch { dragY.snapTo(dragY.value + amount.y) }
                        },
                        onDragEnd = {
                            val centerY = rowTopY + rowH / 2f + dragY.value
                            val target = currentResolveHourAt(centerY)
                            dragging = false
                            scope.launch { dragY.animateTo(0f) }
                            if (target != null) onMove(target)
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { dragY.animateTo(0f) }
                        }
                    )
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = dragState,
                    onDragStopped = {
                        val target = if (offsetX.value < -revealPx / 2f) -revealPx else 0f
                        offsetX.animateTo(target)
                    }
                )
                .semantics {
                    customActions = buildList {
                        add(CustomAccessibilityAction("Delete ${entry.foodName}") {
                            onDelete()
                            true
                        })
                        otherHours.forEach { hour ->
                            add(CustomAccessibilityAction("Move to ${hourLabel(hour)}") {
                                onMove(hour)
                                true
                            })
                        }
                    }
                }
                .clickable {
                    if (offsetX.value != 0f) scope.launch { offsetX.animateTo(0f) } else onClick()
                }
        ) {
            FoodCardContent(entry, foodLayout)
        }
    }
}

@Composable
private fun SelectableFoodCard(
    entry: MealEntry,
    foodLayout: FoodLayoutSettings,
    isSelected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = isSelected, enabled = enabled, role = Role.Checkbox) { onToggle() }
    ) {
        FoodCardContent(entry, foodLayout, isSelected)
    }
}

@Composable
private fun FoodCardContent(
    entry: MealEntry,
    foodLayout: FoodLayoutSettings,
    isSelected: Boolean? = null
) {
    FoodRowContent(
        foodName = entry.foodName,
        quantityLabel = displayQuantity(entry.amount, entry.unitLabel ?: entry.unit),
        proteinG = entry.proteinG,
        carbG = entry.carbG,
        fatG = entry.fatG,
        calories = entry.calories,
        layout = foodLayout,
        isSelected = isSelected
    )
}
