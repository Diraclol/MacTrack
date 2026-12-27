package com.dirac.mactrack.ui.feature.foodsearch

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.data.builder.IngredientBuilderRepository
import com.dirac.mactrack.data.cart.CartItem
import com.dirac.mactrack.data.cart.CartRepository
import com.dirac.mactrack.data.cart.toCartItem
import com.dirac.mactrack.data.cnf.CnfFood
import com.dirac.mactrack.data.cnf.CnfMeasure
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.Recipe
import com.dirac.mactrack.data.food.asFoodItem
import com.dirac.mactrack.data.food.cnfFoodDetail
import com.dirac.mactrack.data.food.foodItemDetail
import com.dirac.mactrack.data.food.withGramsFirst
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import com.dirac.mactrack.data.food.pickPreferredCnfMeasure
import com.dirac.mactrack.data.off.OffLookup
import com.dirac.mactrack.data.off.OffProduct
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

data class CnfSearchHit(
    val food: CnfFood,
    val preferredMeasure: CnfMeasure?,
    val detail: FoodDetail
)

internal data class SearchDayNutrition(
    val date: LocalDate,
    val loggedCalories: Double,
    val remaining: Nutrients?,
    val goal: Nutrients?
)

// A branded food "+" could not add. notFound means Open Food Facts answered but no longer lists it.
data class BrandedAddFailure(val id: String, val notFound: Boolean)

class UnifiedSearchViewModel(
    private val foodRepository: FoodRepository,
    private val cnfRepository: CnfRepository,
    private val cartRepository: CartRepository,
    private val mealEntryRepository: MealEntryRepository,
    private val mealTemplateRepository: MealTemplateRepository,
    private val recipeRepository: RecipeRepository,
    private val ingredientBuilder: IngredientBuilderRepository,
    private val logDateStore: LogDateStore,
    private val openFoodFactsRepository: OpenFoodFactsRepository,
    private val goalRepository: GoalRepository,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val gramsFirst: StateFlow<Boolean> = MutableStateFlow(false)
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val allFoods: StateFlow<List<FoodItem>> = foodRepository.getAllFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val custom: StateFlow<List<FoodItem>> = combine(_query, allFoods) { q, foods ->
        if (q.isBlank()) emptyList() else foods.filter { it.name.contains(q, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // The Foods tab browses every saved food (all when the query is blank, filtered when typing),
    // unlike `custom` above which stays empty until you type (it feeds the All tab).
    val savedFoods: StateFlow<List<FoodItem>> = combine(_query, allFoods) { q, foods ->
        if (q.isBlank()) foods else foods.filter { it.name.contains(q, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Favorited (hearted) saved foods, for the Favorites section in the All tab.
    val favorites: StateFlow<List<FoodItem>> = foodRepository.getFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Watch the ingredient tables too, since a repair can leave the parent name unchanged.
    val incompleteRecipes = recipeRepository.repairIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incompleteMeals = mealTemplateRepository.repairIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<MealTemplate>> = mealTemplateRepository.getTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Saved recipes for the Recipes tab; tapping one opens its detail to log by serving.
    val recipes: StateFlow<List<Recipe>> = recipeRepository.getRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _common = MutableStateFlow<List<CnfSearchHit>>(emptyList())
    val common: StateFlow<List<CnfSearchHit>> = _common.asStateFlow()

    // Open Food Facts NAME-search results (branded / day-to-day items) + whether a network search is in
    // flight. Debounced and offline-safe: stays empty when offline or the query is too short.
    private val _branded = MutableStateFlow<List<OffProduct>>(emptyList())
    val branded: StateFlow<List<OffProduct>> = _branded.asStateFlow()
    private val _searchingBranded = MutableStateFlow(false)
    val searchingBranded: StateFlow<Boolean> = _searchingBranded.asStateFlow()
    private var brandedJob: Job? = null

    private val _brandedAddFailure = MutableStateFlow<BrandedAddFailure?>(null)
    val brandedAddFailure: StateFlow<BrandedAddFailure?> = _brandedAddFailure.asStateFlow()
    fun dismissBrandedAddFailure() { _brandedAddFailure.value = null }

    private fun cart() = cartRepository.forDay(logDateStore.current())
    fun cartItems(date: LocalDate) = cartRepository.forDay(date).items
    val selectedDate = logDateStore.date
    val today = logDateStore.today

    @OptIn(ExperimentalCoroutinesApi::class)
    internal val dayNutrition: StateFlow<SearchDayNutrition?> = selectedDate.flatMapLatest { date ->
        combine(
            mealEntryRepository.getDailyTotals(date.toString(), date.plusDays(1).toString()),
            goalRepository.getGoalForDate(date)
        ) { totals, goal ->
            val logged = totals.firstOrNull()
            SearchDayNutrition(
                date = date,
                loggedCalories = logged?.calories ?: 0.0,
                remaining = goal?.takeIf { it.calorieGoal > 0 }?.let {
                    Nutrients.ZERO.copy(
                        kcal = it.calorieGoal - (logged?.calories ?: 0.0),
                        protein = it.proteinGoalG - (logged?.proteinG ?: 0.0),
                        carb = it.carbGoalG - (logged?.carbG ?: 0.0),
                        fat = it.fatGoalG - (logged?.fatG ?: 0.0)
                    )
                },
                goal = goal?.let {
                    Nutrients.ZERO.copy(
                        kcal = it.calorieGoal, protein = it.proteinGoalG, carb = it.carbGoalG, fat = it.fatGoalG
                    )
                }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Discard cancels only the lookups started for that day.
    private val loads = MutableStateFlow<Map<Job, LocalDate>>(emptyMap())
    val pendingDays = loads.map { it.values.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun hasQueuedFoods(date: LocalDate) =
        cartItems(date).value.isNotEmpty() || date in loads.value.values

    private val _loggingCart = MutableStateFlow(false)
    val loggingCart = _loggingCart.asStateFlow()

    // How many ingredients are in the shared draft, for the picker-mode "Done (N)" button.
    val builderCount: StateFlow<Int> = ingredientBuilder.items
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Recently logged foods that can be reopened (have provenance), for the empty-query view.
    val recent: StateFlow<List<MealEntry>> = mealEntryRepository.getRecentDistinct(20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // The last log of each food while "Show grams first" is on; null when it is off (or still loading).
    @OptIn(ExperimentalCoroutinesApi::class)
    val lastLogged: StateFlow<Map<Pair<String, String>, MealEntry>?> = gramsFirst
        .flatMapLatest { on -> if (on) mealEntryRepository.getLastLogged() else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Saved foods, meals and recipes that fit the selected day after its logged and queued foods.
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val fitSuggestions: StateFlow<List<FitSuggestion>> = dayNutrition.flatMapLatest { day ->
        val goal = day?.goal
        val remaining = day?.remaining
        if (goal == null || remaining == null) flowOf(emptyList())
        else combine(
            cartItems(day.date),
            fitCandidates(foodRepository, mealTemplateRepository, recipeRepository, lastLogged)
        ) { queued, candidates ->
            val left = queued.fold(remaining) { sum, item -> sum + item.nutrients * -1.0 }
            rankFits(goal, left, candidates)
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun goToFoods(hour: Int) = selectedDate.flatMapLatest { date ->
        mealEntryRepository.getGoToFoods(date, hour)
    }

    init {
        savedState.get<String>("query")?.takeIf { it.isNotBlank() }?.let(::onQueryChange)
    }

    fun onQueryChange(q: String) {
        savedState["query"] = q
        _query.value = q
        viewModelScope.launch {
            val hits = withContext(Dispatchers.IO) {
                val foods = cnfRepository.search(q)
                val byCode = cnfRepository.measuresForCodes(foods.map { it.code })
                foods.map {
                    val measures = byCode[it.code].orEmpty()
                    CnfSearchHit(it, pickPreferredCnfMeasure(measures), cnfFoodDetail(it, measures))
                }
            }
            if (_query.value == q) _common.value = hits
        }
        // Debounced Open Food Facts NAME search (network) for branded items. Cancel the pending call on
        // each keystroke; only fire after a short pause and for queries of a few characters.
        brandedJob?.cancel()
        if (q.trim().length < 3) {
            _branded.value = emptyList()
            _searchingBranded.value = false
            return
        }
        brandedJob = viewModelScope.launch {
            delay(400)
            _searchingBranded.value = true
            try {
                val results = openFoodFactsRepository.searchByName(q)
                if (_query.value == q) _branded.value = results
            } finally {
                if (_query.value == q) _searchingBranded.value = false
            }
        }
    }

    // Toggle a saved food's heart. Custom foods only (favorite is a food_items column).
    fun toggleFavorite(food: FoodItem) {
        viewModelScope.launch { foodRepository.setFavorite(food.id, !food.favorite) }
    }

    fun addToCart(source: String, id: String) {
        val showGrams = gramsFirst.value
        queueFoods {
            // Read before a slow branded lookup, so "+" adds the portion the row was showing.
            val last = if (showGrams) mealEntryRepository.getLastLogged().first()[source to id] else null
            val food = when (source) {
                "cnf" -> cnfRepository.getFood(id.toIntOrNull() ?: -1)?.let { cnfFoodDetail(it, cnfRepository.measures(it.code)) }
                "custom" -> foodRepository.getFood(id)?.let { foodItemDetail(it) }
                "branded" -> when (val result = openFoodFactsRepository.lookup(id)) {
                    is OffLookup.Found -> result.food
                    OffLookup.NotFound, OffLookup.Unavailable -> {
                        _brandedAddFailure.value = BrandedAddFailure(id, result == OffLookup.NotFound)
                        null
                    }
                }
                else -> null
            } ?: return@queueFoods emptyList()
            val detail = (if (showGrams) food.withGramsFirst(last) else null) ?: food
            val unit = detail.units.find { it.label == detail.defaultUnitLabel }
                ?: detail.units.firstOrNull() ?: return@queueFoods emptyList()
            listOf(detail.toCartItem(detail.defaultAmount, unit, source, id))
        }
    }

    fun addRecentToCart(entry: MealEntry) {
        if (!_loggingCart.value) cart().add(entry.toCartItem())
    }

    fun updateCartPortion(id: String, amount: Double, unit: PortionUnit, keepExactQuantity: Boolean) {
        if (!_loggingCart.value) cart().updatePortion(id, amount, unit, keepExactQuantity)
    }

    fun removeCartItem(id: String) {
        if (!_loggingCart.value) cart().remove(id)
    }

    private fun queueFoods(load: suspend () -> List<CartItem>) {
        if (_loggingCart.value) return
        // A branded lookup can finish after midnight. Keep the original destination.
        val date = logDateStore.current()
        viewModelScope.launch {
            val job = coroutineContext.job
            loads.value += job to date
            try {
                val items = withContext(Dispatchers.IO) { load() }
                cartRepository.forDay(date).addAll(items)
            } finally {
                loads.value -= job
            }
        }
    }

    // Picker mode: add a searched food to the shared meal/recipe draft as one serving. Meal and
    // recipe ingredients reference food_items rows, so a Common (CNF) food is first imported into
    // food_items (idempotent upsert keyed by its deterministic "cnf_<code>" id, same as food search
    // does). Branded/other sources aren't supported as ingredients yet and are ignored.
    fun addIngredient(source: String, id: String, name: String) {
        viewModelScope.launch {
            val foodId = when (source) {
                "custom" -> id
                "cnf" -> {
                    val cnf = withContext(Dispatchers.IO) { cnfRepository.getFood(id.toIntOrNull() ?: -1) }
                        ?: return@launch
                    foodRepository.addFood(cnf.asFoodItem())
                    "cnf_${cnf.code}"
                }
                else -> return@launch
            }
            ingredientBuilder.add(foodId, name)
        }
    }

    // Add every food in a saved meal to the cart (each staged at the meal's recorded servings),
    // so meals flow through the same cart -> Log path as individual foods.
    fun addTemplateToCart(templateId: String) {
        queueFoods {
            mealTemplateRepository.getItems(templateId).map { item ->
                val food = foodRepository.getFood(item.foodId) ?: return@queueFoods emptyList()
                val detail = foodItemDetail(food)
                val unit = detail.units.find { it.label == detail.defaultUnitLabel }
                    ?: detail.units.firstOrNull() ?: return@queueFoods emptyList()
                detail.toCartItem(item.amount, unit, "custom", food.id)
            }
        }
    }

    // One-off macro entry logged to the selected day (not saved as a reusable food).
    fun quickAdd(
        name: String, calories: Double, protein: Double, carb: Double, fat: Double,
        targetHour: Int?, onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val now = LocalTime.now()
            mealEntryRepository.logEntry(
                MealEntry(
                    date = logDateStore.current().toString(),
                    timeMinutes = targetHour?.times(60) ?: (now.hour * 60 + now.minute),
                    foodName = name.ifBlank { "Quick add" }, amount = 1.0, quantity = 1.0, unit = "serving",
                    calories = calories, proteinG = protein, carbG = carb, fatG = fat,
                    sourceType = "quick", unitLabel = "serving", updatedAt = System.currentTimeMillis()
                )
            )
            onDone()
        }
    }

    fun logCart(day: LocalDate, targetHour: Int?, onDone: () -> Unit, onFailure: () -> Unit) {
        if (day != logDateStore.current() || _loggingCart.value || day in loads.value.values) return
        val cart = cartRepository.forDay(day)
        val items = cart.items.value
        if (items.isEmpty()) return
        _loggingCart.value = true
        viewModelScope.launch {
            val now = LocalTime.now()
            val tm = targetHour?.times(60) ?: (now.hour * 60 + now.minute)
            val date = day.toString()
            val entries = items.map { ci ->
                MealEntry(
                    id = ci.id, date = date, timeMinutes = tm, foodName = ci.name,
                    amount = ci.amount, quantity = ci.quantity, unit = ci.unit,
                    calories = ci.nutrients.kcal, proteinG = ci.nutrients.protein, carbG = ci.nutrients.carb, fatG = ci.nutrients.fat,
                    fiberG = ci.nutrients.fiber, sugarG = ci.nutrients.sugar, satFatG = ci.nutrients.satFat,
                    sodiumMg = ci.nutrients.sodium, potassiumMg = ci.nutrients.potassium, cholesterolMg = ci.nutrients.cholesterol,
                    caffeineMg = ci.nutrients.caffeine,
                    sourceType = ci.sourceType, sourceId = ci.sourceId, unitLabel = ci.unitLabel,
                    updatedAt = System.currentTimeMillis()
                )
            }
            try {
                mealEntryRepository.logEntries(entries)
                cart.clear()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure()
                return@launch
            } finally {
                _loggingCart.value = false
            }
            onDone()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MacTrackApplication
                UnifiedSearchViewModel(
                    app.foodRepository, app.cnfRepository, app.cartRepository, app.mealEntryRepository,
                    app.mealTemplateRepository, app.recipeRepository, app.ingredientBuilder, app.logDateStore,
                    app.openFoodFactsRepository, app.goalRepository, createSavedStateHandle(),
                    app.themeRepository.gramsFirst
                )
            }
        }
    }

    fun discardCart(day: LocalDate) {
        if (_loggingCart.value || day != logDateStore.current()) return
        loads.value.filterValues { it == day }.keys.forEach { it.cancel() }
        cartRepository.forDay(day).clear()
    }
}
