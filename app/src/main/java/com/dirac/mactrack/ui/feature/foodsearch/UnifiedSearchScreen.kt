package com.dirac.mactrack.ui.feature.foodsearch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirac.mactrack.ui.common.parseNumber
import com.dirac.mactrack.ui.common.numberError
import com.dirac.mactrack.ui.common.isBadNumber
import com.dirac.mactrack.data.food.foodIcon
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.ui.common.CreateMenuItem
import com.dirac.mactrack.ui.common.EmptyHint
import com.dirac.mactrack.ui.common.FoodThumbnail
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.foodItemDetail
import com.dirac.mactrack.data.food.withGramsFirst
import com.dirac.mactrack.data.off.OffProduct
import com.dirac.mactrack.data.off.asFoodDetail
import com.dirac.mactrack.ui.common.displayPortionAmount
import com.dirac.mactrack.ui.common.logDestinationLabel
import java.time.LocalTime
import kotlin.math.roundToInt

internal fun servingText(amount: Double): String =
    if (amount.isFinite()) java.math.BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()
    else amount.toString()

// The row text while "Show grams first" is on (lastLogged is null when it is off). Null keeps the row's
// usual serving text. Picker rows never use it, because "+" there adds one serving.
internal fun gramsFirstLine(
    lastLogged: Map<Pair<String, String>, MealEntry>?, source: String, id: String, hasCalories: Boolean = true,
    food: () -> FoodDetail
): String? {
    if (lastLogged == null) return null
    val last = lastLogged[source to id]
    val start = food().withGramsFirst(last) ?: return null
    val unit = start.units.first { it.label == start.defaultUnitLabel }
    val n = unit.per * start.defaultAmount
    val nutrition = "${caloriesText(n.kcal, hasCalories)} · ${n.protein.roundToInt()}P ${n.carb.roundToInt()}C ${n.fat.roundToInt()}F"
    return if (last == null) "$nutrition · per 100 g"
    else "Last ${displayPortionAmount(start.defaultAmount)} ${unit.label} · $nutrition"
}

private fun caloriesText(kcal: Double, listed: Boolean) =
    if (listed) "${kcal.roundToInt()} cal" else "No calories listed"

// A branded search row's text.
internal fun brandedLine(p: OffProduct, lastLogged: Map<Pair<String, String>, MealEntry>?): String {
    gramsFirstLine(lastLogged, "branded", p.code, p.hasCalories) { p.asFoodDetail() }?.let { return it }
    val scale = p.defaultGrams / 100.0
    val portionLabel = if (p.hasDeclaredServing) p.defaultServingLabel else "100 g (weight fallback)"
    return "${caloriesText(p.kcalPer100 * scale, p.hasCalories)} · ${(p.proteinPer100 * scale).roundToInt()}P ${(p.carbPer100 * scale).roundToInt()}C ${(p.fatPer100 * scale).roundToInt()}F · per $portionLabel"
}

private val TABS = listOf("All", "Foods", "Meals", "Recipes", "Quick")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedSearchScreen(
    onOpenFood: (String, String) -> Unit,
    onLoggedCart: () -> Unit,
    onBack: () -> Unit,
    picker: String = "",
    targetHour: Int? = null,
    onDonePicking: () -> Unit = {},
    onCreateFood: () -> Unit = {},
    onCreateMeal: () -> Unit = {},
    onCreateRecipe: () -> Unit = {},
    onRepairMeal: (String) -> Unit = {},
    onRepairRecipe: (String) -> Unit = {},
    onScanBarcode: () -> Unit = {},
    onOpenAiPhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val viewModel: UnifiedSearchViewModel = viewModel(factory = UnifiedSearchViewModel.Factory)
    val query by viewModel.query.collectAsState()
    val custom by viewModel.custom.collectAsState()
    val common by viewModel.common.collectAsState()
    val branded by viewModel.branded.collectAsState()
    val searchingBranded by viewModel.searchingBranded.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val cartItems by key(selectedDate) {
        viewModel.cartItems(selectedDate).collectAsState()
    }
    val pendingDays by viewModel.pendingDays.collectAsState()
    val adding = selectedDate in pendingDays
    val loggingCart by viewModel.loggingCart.collectAsState()
    val brandedAddFailure by viewModel.brandedAddFailure.collectAsState()
    val cartCount = cartItems.size
    val builderCount by viewModel.builderCount.collectAsState()
    val recent by viewModel.recent.collectAsState()
    val savedFoods by viewModel.savedFoods.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val recipes by viewModel.recipes.collectAsState()
    val focusManager = LocalFocusManager.current

    // Picker mode: the screen is reused to pick ingredients for a meal/recipe. It adds picked foods
    // to the shared draft instead of the cart, drops the Meals/Quick tabs and barcode, and swaps the
    // "Log" action for "Done". `picker` is "meal" or "recipe" (blank = normal log-to-today mode).
    val isPicker = picker.isNotBlank()
    val tabs = if (isPicker) listOf("All", "Foods") else TABS
    val searchHour = remember(targetHour) { targetHour ?: LocalTime.now().hour }
    val today by viewModel.today.collectAsState()
    val destination = logDestinationLabel(selectedDate, targetHour, today)
    val nutrition = if (isPicker) null else {
        val dayNutrition by viewModel.dayNutrition.collectAsState()
        dayNutrition?.takeIf { it.date == selectedDate }
    }

    var tab by rememberSaveable { mutableStateOf(0) }
    val quickAddState = rememberSaveableStateHolder()
    var showDiscardDialog by remember(selectedDate) { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showQueue by rememberSaveable(selectedDate) { mutableStateOf(false) }
    var showLogError by remember(selectedDate) { mutableStateOf(false) }
    val canLog = cartCount > 0 && !adding && !loggingCart
    fun logQueue() = viewModel.logCart(selectedDate, targetHour, onLoggedCart) { showLogError = true }

    // back returns to the Create screen in picker mode; otherwise it guards a non-empty cart.
    fun attemptBack() {
        if (loggingCart) return
        if (showQueue) showQueue = false
        else if (isPicker) onDonePicking()
        else if (viewModel.hasQueuedFoods(selectedDate)) showDiscardDialog = true
        else onBack()
    }
    BackHandler(enabled = true) { attemptBack() }

    // The search field shows on every browsing tab; only Quick add (its own form) hides it.
    val showSearchBar = isPicker || tabs[tab] != "Quick"
    val showQueueActions = !isPicker && (cartCount > 0 || adding)

    // imePadding lifts the docked bottom bar above the keyboard when it opens.
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { attemptBack() }, enabled = !loggingCart) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (isPicker && picker == "recipe") "Add ingredient" else "Add food",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                if (!isPicker) {
                    Text(destination, style = MaterialTheme.typography.labelLarge)
                }
                if (nutrition != null) {
                    val remaining = nutrition.remaining?.kcal
                    val label = when {
                        remaining == null -> "${nutrition.loggedCalories.roundToInt()} kcal logged"
                        remaining < 0 -> "${(-remaining).roundToInt()} kcal over"
                        else -> "${remaining.roundToInt()} kcal left"
                    }
                    Text(label, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (isPicker) {
                Button(onClick = onDonePicking) {
                    Text(if (builderCount > 0) "Done ($builderCount)" else "Done")
                }
            } else {
                Text(
                    if (loggingCart) "Logging…" else "$cartCount staged",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                FilledTonalIconButton(onClick = { logQueue() }, enabled = canLog) {
                    val label = if (cartCount == 1) "Log 1 staged entry" else "Log $cartCount staged entries"
                    Icon(Icons.Filled.Check, contentDescription = label)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { i, title ->
                FilterChip(
                    selected = tab == i,
                    onClick = { tab = i },
                    label = { Text(title) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = null
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
            when (tab) {
                0 -> AllTab(query, recent, custom, common, branded, searchingBranded, onOpenFood, viewModel, isPicker, searchHour)
                1 -> FoodsTab(savedFoods, onOpenFood, viewModel, isPicker)
                2 -> MealsTab(query, templates, viewModel, onRepairMeal)
                3 -> RecipesTab(query, recipes, onOpenFood, viewModel, onRepairRecipe)
                else -> quickAddState.SaveableStateProvider("quick-add") {
                    QuickAddTab(viewModel, targetHour, onLoggedCart)
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 8.dp),
            shape = MaterialTheme.shapes.large,
            color = if (showSearchBar || showQueueActions) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                if (showQueueActions) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) {
                            TextButton(
                                onClick = { focusManager.clearFocus(); showQueue = true },
                                enabled = cartCount > 0 && !loggingCart
                            ) {
                                Text(if (cartCount == 0) "Adding foods…" else "$cartCount queued · Review")
                            }
                        }
                        if (cartCount > 0) {
                            Button(onClick = { logQueue() }, enabled = canLog) {
                                Text(if (loggingCart) "Logging…" else "Log $cartCount")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showSearchBar) {
                        // Branded products can't be ingredients in picker mode.
                        val shortcuts: (@Composable () -> Unit)? = if (isPicker) null else {
                            {
                                Row {
                                    if (onOpenAiPhoto != null) {
                                        IconButton(
                                            onClick = { focusManager.clearFocus(); onOpenAiPhoto() },
                                            enabled = !loggingCart
                                        ) {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Choose food photo for AI")
                                        }
                                    }
                                    IconButton(onClick = onScanBarcode) {
                                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan a barcode")
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = query,
                            onValueChange = viewModel::onQueryChange,
                            placeholder = { Text("Search for a food") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = shortcuts,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    FilledTonalIconButton(onClick = { if (isPicker) onCreateFood() else showCreate = true }) {
                        Icon(Icons.Filled.Add, contentDescription = if (isPicker) "Create food" else "Create food, meal, or recipe")
                    }
                }
            }
        }
    }

    if (showQueue && !isPicker) {
        QueuedFoodsSheet(
            items = cartItems,
            destination = destination,
            remaining = nutrition?.remaining,
            hasDayNutrition = nutrition != null,
            canLog = canLog,
            logging = loggingCart,
            onDismiss = { if (!loggingCart) showQueue = false },
            onRemove = viewModel::removeCartItem,
            onUpdate = viewModel::updateCartPortion,
            onLog = { logQueue() }
        )
    }

    if (showLogError) {
        AlertDialog(
            onDismissRequest = { showLogError = false },
            title = { Text("Couldn’t log foods") },
            text = { Text("Your foods are still queued. Try logging them again.") },
            confirmButton = { TextButton(onClick = { showLogError = false }) { Text("OK") } }
        )
    }

    brandedAddFailure?.let { failure ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBrandedAddFailure,
            title = { Text(if (failure.notFound) "Food not found" else "Couldn’t reach Open Food Facts") },
            text = {
                Text(
                    if (failure.notFound) "Open Food Facts no longer lists this food, so it wasn’t added."
                    else "The food wasn’t added. Check your connection and try again."
                )
            },
            confirmButton = {
                if (failure.notFound) {
                    TextButton(onClick = viewModel::dismissBrandedAddFailure) { Text("OK") }
                } else {
                    TextButton(onClick = {
                        viewModel.dismissBrandedAddFailure()
                        viewModel.addToCart("branded", failure.id)
                    }) { Text("Try again") }
                }
            },
            dismissButton = if (failure.notFound) null else {
                { TextButton(onClick = viewModel::dismissBrandedAddFailure) { Text("Cancel") } }
            }
        )
    }

    if (showCreate) {
        ModalBottomSheet(
            onDismissRequest = { showCreate = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            CreateMenuItem(Icons.Filled.Fastfood, "Create Food") { showCreate = false; onCreateFood() }
            CreateMenuItem(Icons.Filled.Restaurant, "Create Meal") { showCreate = false; onCreateMeal() }
            CreateMenuItem(Icons.Filled.MenuBook, "Create Recipe") { showCreate = false; onCreateRecipe() }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard queued foods?") },
            text = { Text("Leaving now will clear this day’s queue.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.discardCart(selectedDate)
                    showDiscardDialog = false
                    onBack()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AllTab(
    query: String,
    recent: List<com.dirac.mactrack.data.entity.MealEntry>,
    custom: List<com.dirac.mactrack.data.entity.FoodItem>,
    common: List<CnfSearchHit>,
    branded: List<OffProduct>,
    searchingBranded: Boolean,
    onOpenFood: (String, String) -> Unit,
    viewModel: UnifiedSearchViewModel,
    isPicker: Boolean,
    searchHour: Int
) {
    val favorites by viewModel.favorites.collectAsState()
    val lastLogged = if (isPicker) null else viewModel.lastLogged.collectAsState().value
    val goTo = if (!isPicker && query.isBlank()) {
        val foods by remember(viewModel, searchHour) { viewModel.goToFoods(searchHour) }
            .collectAsState(initial = emptyList())
        foods
    } else emptyList()
    val fits = if (!isPicker && query.isBlank()) viewModel.fitSuggestions.collectAsState().value else emptyList()
    val otherRecent = remember(recent, goTo) {
        val suggested = goTo.map { it.sourceType to it.sourceId }.toSet()
        recent.filterNot { (it.sourceType to it.sourceId) in suggested }
    }

    @Composable
    fun HistoryRow(entry: MealEntry) {
        val sourceId = entry.sourceId ?: return
        FoodRow(
            name = entry.foodName,
            line = "Last ${displayPortionAmount(entry.amount)} ${entry.unitLabel ?: entry.unit} · " +
                "${entry.calories.roundToInt()} cal · ${entry.proteinG.roundToInt()}P ${entry.carbG.roundToInt()}C ${entry.fatG.roundToInt()}F",
            onOpen = {
                if (isPicker) viewModel.addIngredient(entry.sourceType, sourceId, entry.foodName)
                else onOpenFood(entry.sourceType, sourceId)
            },
            onAdd = {
                if (isPicker) viewModel.addIngredient(entry.sourceType, sourceId, entry.foodName)
                else viewModel.addRecentToCart(entry)
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (query.isBlank()) {
            if (goTo.isNotEmpty()) {
                item { SectionLabel("Go-to foods") }
                items(goTo, key = { "go_to_${it.id}" }) { HistoryRow(it) }
            }
            fitSuggestionRows(fits, onOpenFood, viewModel)
            if (otherRecent.isNotEmpty()) {
                item { SectionLabel("Recent") }
                items(otherRecent, key = { "r_${it.id}" }) { HistoryRow(it) }
            }
            // Favorites sit after Recent, before anything else.
            if (favorites.isNotEmpty()) {
                item { SectionLabel("Favorites") }
                items(items = favorites, key = { "f_" + it.id }) { food ->
                    FoodRow(
                        name = food.name,
                        line = gramsFirstLine(lastLogged, "custom", food.id) { foodItemDetail(food) }
                            ?: "${food.calories.roundToInt()} cal · ${food.proteinG.roundToInt()}P ${food.carbG.roundToInt()}C ${food.fatG.roundToInt()}F · per ${servingText(food.servingSize)} ${food.servingUnit}",
                        onOpen = { if (isPicker) viewModel.addIngredient("custom", food.id, food.name) else onOpenFood("custom", food.id) },
                        onAdd = { if (isPicker) viewModel.addIngredient("custom", food.id, food.name) else viewModel.addToCart("custom", food.id) },
                        favorite = food.favorite,
                        onToggleFavorite = { viewModel.toggleFavorite(food) },
                        emojiOverride = food.emoji
                    )
                }
            }
            if (recent.isEmpty() && favorites.isEmpty()) {
                item { EmptyHint("Search for a food below, or add one from your saved Foods and Meals.") }
            }
        } else {
            if (custom.isNotEmpty()) {
                item { SectionLabel("Foods") }
                items(items = custom, key = { "c_" + it.id }) { food ->
                    FoodRow(
                        name = food.name,
                        line = gramsFirstLine(lastLogged, "custom", food.id) { foodItemDetail(food) }
                            ?: "${food.calories.roundToInt()} cal · ${food.proteinG.roundToInt()}P ${food.carbG.roundToInt()}C ${food.fatG.roundToInt()}F · per ${servingText(food.servingSize)} ${food.servingUnit}",
                        onOpen = { if (isPicker) viewModel.addIngredient("custom", food.id, food.name) else onOpenFood("custom", food.id) },
                        onAdd = { if (isPicker) viewModel.addIngredient("custom", food.id, food.name) else viewModel.addToCart("custom", food.id) },
                        favorite = food.favorite,
                        onToggleFavorite = { viewModel.toggleFavorite(food) },
                        emojiOverride = food.emoji
                    )
                }
            }
            if (common.isNotEmpty()) {
                item { SectionLabel("Common") }
                items(items = common, key = { "n_" + it.food.code }) { hit ->
                    val food = hit.food
                    val measure = hit.preferredMeasure
                    val scale = (measure?.grams ?: 100.0) / 100.0
                    val portionLabel = measure?.let { "${it.description} (${it.grams.roundToInt()} g)" } ?: "100 g"
                    FoodRow(
                        name = food.name,
                        line = gramsFirstLine(lastLogged, "cnf", food.code.toString()) { hit.detail }
                            ?: "${(food.kcal * scale).roundToInt()} cal · ${(food.protein * scale).roundToInt()}P ${(food.carb * scale).roundToInt()}C ${(food.fat * scale).roundToInt()}F · per $portionLabel",
                        onOpen = { if (isPicker) viewModel.addIngredient("cnf", food.code.toString(), food.name) else onOpenFood("cnf", food.code.toString()) },
                        onAdd = { if (isPicker) viewModel.addIngredient("cnf", food.code.toString(), food.name) else viewModel.addToCart("cnf", food.code.toString()) }
                    )
                }
            }
            // Branded (Open Food Facts, online). Not usable as meal/recipe ingredients yet, so hidden in
            // picker mode (like the barcode scanner). A short "Searching online..." shows while it loads.
            if (!isPicker && (branded.isNotEmpty() || searchingBranded)) {
                item { SectionLabel("Branded") }
                if (branded.isEmpty() && searchingBranded) {
                    item { EmptyHint("Searching online…") }
                } else {
                    items(items = branded, key = { "b_" + it.code }) { p ->
                        FoodRow(
                            name = p.name,
                            line = brandedLine(p, lastLogged),
                            onOpen = { onOpenFood("branded", p.code) },
                            onAdd = { viewModel.addToCart("branded", p.code) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodsTab(
    savedFoods: List<com.dirac.mactrack.data.entity.FoodItem>,
    onOpenFood: (String, String) -> Unit,
    viewModel: UnifiedSearchViewModel,
    isPicker: Boolean
) {
    val lastLogged = if (isPicker) null else viewModel.lastLogged.collectAsState().value
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (savedFoods.isEmpty()) {
            item { EmptyHint("No saved foods yet. Foods you create show up here.") }
        }
        items(items = savedFoods, key = { it.id }) { food ->
            FoodRow(
                name = food.name,
                line = gramsFirstLine(lastLogged, "custom", food.id) { foodItemDetail(food) }
                    ?: "${food.calories.roundToInt()} cal · ${food.proteinG.roundToInt()}P ${food.carbG.roundToInt()}C ${food.fatG.roundToInt()}F · per ${servingText(food.servingSize)} ${food.servingUnit}",
                onOpen = { if (isPicker) viewModel.addIngredient("custom", food.id, food.name) else onOpenFood("custom", food.id) },
                onAdd = { if (isPicker) viewModel.addIngredient("custom", food.id, food.name) else viewModel.addToCart("custom", food.id) },
                favorite = food.favorite,
                onToggleFavorite = { viewModel.toggleFavorite(food) },
                emojiOverride = food.emoji
            )
        }
    }
}

@Composable
private fun MealsTab(
    query: String,
    templates: List<com.dirac.mactrack.data.entity.MealTemplate>,
    viewModel: UnifiedSearchViewModel,
    onRepair: (String) -> Unit
) {
    val incomplete by viewModel.incompleteMeals.collectAsState()
    val shown = if (query.isBlank()) templates
        else templates.filter { it.name.contains(query.trim(), ignoreCase = true) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (shown.isEmpty()) {
            item {
                EmptyHint(
                    if (query.isBlank()) "No saved meals yet. Create repeatable meals from the More screen."
                    else "No meals match \"$query\"."
                )
            }
        }
        items(items = shown, key = { it.id }) { template ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🍱", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 12.dp))
                    Text(template.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (template.id in incomplete) {
                        TextButton(onClick = { onRepair(template.id) }) { Text("Repair") }
                    } else IconButton(onClick = { viewModel.addTemplateToCart(template.id) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add ${template.name} to cart")
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipesTab(
    query: String,
    recipes: List<com.dirac.mactrack.data.entity.Recipe>,
    onOpenFood: (String, String) -> Unit,
    viewModel: UnifiedSearchViewModel,
    onRepair: (String) -> Unit
) {
    val incomplete by viewModel.incompleteRecipes.collectAsState()
    val shown = if (query.isBlank()) recipes
        else recipes.filter { it.name.contains(query.trim(), ignoreCase = true) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (shown.isEmpty()) {
            item {
                EmptyHint(
                    if (query.isBlank()) "No saved recipes yet. Create one in the Kitchen."
                    else "No recipes match \"$query\"."
                )
            }
        }
        items(items = shown, key = { it.id }) { recipe ->
            val needsRepair = recipe.id in incomplete
            val open = { if (needsRepair) onRepair(recipe.id) else onOpenFood("recipe", recipe.id) }
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(foodIcon(recipe.emoji, recipe.name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 12.dp))
                    Text(recipe.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (needsRepair) {
                        TextButton(onClick = open) { Text("Repair") }
                    } else IconButton(onClick = open) {
                        Icon(Icons.Filled.Add, contentDescription = "Log ${recipe.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddTab(viewModel: UnifiedSearchViewModel, targetHour: Int?, onDone: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var calories by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carb by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var showDrink by rememberSaveable { mutableStateOf(false) }

    if (showDrink) {
        DrinkCalculator(
            onLog = { drinkName, kcal, carbG -> viewModel.quickAdd(drinkName, kcal, 0.0, carbG, 0.0, targetHour, onDone) },
            onClose = { showDrink = false }
        )
        return
    }

    val p = parseNumber(protein) ?: 0.0
    val c = parseNumber(carb) ?: 0.0
    val f = parseNumber(fat) ?: 0.0
    val macroKcal = p * 4 + c * 4 + f * 9

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Quick add", style = MaterialTheme.typography.titleMedium)
        Text(
            "A one-off entry for the selected day. Not saved as a reusable food.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { showDrink = true }) { Text("Alcoholic drink calculator") }
        val fieldShape = RoundedCornerShape(16.dp)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (optional)") }, shape = fieldShape, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(
            value = calories, onValueChange = { calories = it },
            label = { Text("Calories (blank = use macro sum)") },
            isError = isBadNumber(calories),
            supportingText = numberError(calories),
            shape = fieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Text("Macro sum: ${macroKcal.roundToInt()} kcal", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = protein, onValueChange = { protein = it }, label = { Text("Protein (g)") }, isError = isBadNumber(protein), supportingText = numberError(protein), shape = fieldShape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = carb, onValueChange = { carb = it }, label = { Text("Carbs (g)") }, isError = isBadNumber(carb), supportingText = numberError(carb), shape = fieldShape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text("Fat (g)") }, isError = isBadNumber(fat), supportingText = numberError(fat), shape = fieldShape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(
            onClick = {
                val cal = parseNumber(calories) ?: macroKcal
                viewModel.quickAdd(name, cal, p, c, f, targetHour, onDone)
            },
            enabled = listOf(calories, protein, carb, fat).none { isBadNumber(it) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add to food log")
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall)
}

@Composable
internal fun FoodRow(
    name: String,
    line: String,
    onOpen: (() -> Unit)?,
    onAdd: () -> Unit,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
    emojiOverride: String? = null,
    addLabel: String = "Add $name to cart"
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FoodThumbnail(foodIcon(emojiOverride, name), modifier = Modifier.padding(end = 10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Heart only shows for saved (custom) foods; recent/common rows pass favorite = null.
            if (favorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (favorite) "Remove $name from favorites" else "Add $name to favorites",
                        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalIconButton(
                onClick = onAdd,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.Filled.Add, contentDescription = addLabel)
            }
        }
    }
}

