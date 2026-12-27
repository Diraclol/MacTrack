package com.dirac.mactrack.ui.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.cart.mealCartItems
import com.dirac.mactrack.data.cart.toMealEntry
import com.dirac.mactrack.data.dao.FoodLogChange
import com.dirac.mactrack.data.dao.HandledRecurring
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.PortionUnit
import com.dirac.mactrack.data.food.entryFoodDetail
import com.dirac.mactrack.data.food.stagePortion
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.data.session.SelectedDayPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withContext
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

internal data class DayCalorieProgress(val calories: Double, val goal: Double) {
    val fraction: Float get() = (calories / goal).coerceIn(0.0, 1.0).toFloat()
    val nearGoal: Boolean get() = calories in (goal * 0.95)..(goal * 1.05)
}

// A snackbar message, with the change it can undo if there is one. Not a data class: two equal-looking
// deletes are still two notices.
internal class FoodLogNotice(val message: String, val undo: FoodLogChange? = null)

internal fun entryCount(count: Int): String = if (count == 1) "1 entry" else "$count entries"

// The recipe a logged entry came from, or null when it wasn't a recipe or the recipe is gone.
internal fun editableRecipeId(entry: MealEntry, recipeIds: Set<String>): String? =
    entry.sourceId?.takeIf { entry.sourceType == "recipe" && it in recipeIds }

// New rows for the same logged food on another day: only the id, date, time and timestamps change, the
// nutrition stays exactly as it was logged. A null hour keeps each entry's own time.
internal fun copiesFor(entries: List<MealEntry>, date: LocalDate, hour: Int?, now: Long): List<MealEntry> =
    entries.map { entry ->
        entry.copy(
            id = UUID.randomUUID().toString(),
            date = date.toString(),
            timeMinutes = hour?.times(60) ?: entry.timeMinutes,
            createdAt = now,
            updatedAt = now
        )
    }

class MealLogViewModel(
    private val mealEntryRepository: MealEntryRepository,
    private val goalRepository: GoalRepository,
    private val cnfRepository: CnfRepository,
    private val foodRepository: FoodRepository,
    private val mealTemplateRepository: MealTemplateRepository,
    recipeRepository: RecipeRepository,
    private val logDateStore: LogDateStore
) : ViewModel() {

    // The day the log is viewing (and logging to). Shared so the add flow lands entries here.
    val selectedDate: StateFlow<LocalDate> = logDateStore.date
    val today: StateFlow<LocalDate> = logDateStore.today

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayEntries: StateFlow<List<MealEntry>> = logDateStore.date
        .flatMapLatest { mealEntryRepository.getEntriesForDate(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Recipes that still exist, so an entry only offers "Edit recipe" while there is one to edit.
    val recipeIds: StateFlow<Set<String>> = recipeRepository.getRecipes()
        .map { recipes -> recipes.mapTo(mutableSetOf()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    // Recurring meals still waiting to be logged or skipped. Kept apart from todayEntries on purpose.
    internal val recurring: StateFlow<List<RecurringSuggestion>> = combine(
        logDateStore.date, logDateStore.today,
        mealTemplateRepository.getRecurring(), mealTemplateRepository.repairIds()
    ) { viewed, today, rules, incomplete -> recurringSuggestions(viewed, today, rules, incomplete) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectDate(date: LocalDate) { logDateStore.set(date) }
    fun shiftDay(delta: Long) { logDateStore.set(logDateStore.current().plusDays(delta)) }
    fun goToToday() { logDateStore.today() }
    internal fun currentSlot(): LogSlot = logDateStore.currentSlot()

    @OptIn(ExperimentalCoroutinesApi::class)
    val goal: StateFlow<Goal?> = logDateStore.date
        .flatMapLatest { goalRepository.getGoalForDate(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    internal fun weekCalorieProgress(start: LocalDate): Flow<Map<LocalDate, DayCalorieProgress>> {
        val dates = List(7) { start.plusDays(it.toLong()) }
        val goals = combine(dates.map(goalRepository::getGoalForDate)) { it.toList() }
        val totals = mealEntryRepository.getDailyTotals(start.toString(), start.plusDays(7).toString())
        return combine(totals, goals) { entries, weekGoals ->
            val caloriesByDate = entries.associate { it.date to it.calories }
            buildMap {
                dates.zip(weekGoals).forEach { (date, dayGoal) ->
                    val target = dayGoal?.calorieGoal
                    if (target != null && target > 0) {
                        put(date, DayCalorieProgress(caloriesByDate[date.toString()] ?: 0.0, target))
                    }
                }
            }
        }
    }

    // The full portion list for the entry being edited in the bottom sheet, loaded lazily so
    // the pad can offer every unit, not just the one that was logged. Null until it loads; the
    // sheet uses a synchronous snapshot fallback meanwhile.
    private val _editDetail = MutableStateFlow<FoodDetail?>(null)
    val editDetail: StateFlow<FoodDetail?> = _editDetail.asStateFlow()

    fun loadEditDetail(entry: MealEntry) {
        _editDetail.value = null
        viewModelScope.launch {
            _editDetail.value = withContext(Dispatchers.IO) {
                entryFoodDetail(entry, cnfRepository, foodRepository)
            }
        }
    }

    fun clearEditDetail() {
        _editDetail.value = null
    }

    // Rewrite an entry to a new amount + unit using that unit's per-unit values (same row id).
    fun updateEntry(entry: MealEntry, amount: Double, unit: PortionUnit, keepExactQuantity: Boolean = false) {
        if (amount <= 0.0) return
        val staged = stagePortion(amount, unit, keepExactQuantity)
        val s = staged.nutrients
        viewModelScope.launch {
            mealEntryRepository.logEntry(
                entry.copy(
                    amount = amount, quantity = staged.quantity, unit = staged.unit,
                    calories = s.kcal, proteinG = s.protein, carbG = s.carb, fatG = s.fat,
                    fiberG = s.fiber, sugarG = s.sugar, satFatG = s.satFat,
                    sodiumMg = s.sodium, potassiumMg = s.potassium, cholesterolMg = s.cholesterol,
                    caffeineMg = s.caffeine,
                    unitLabel = unit.label,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteEntry(entry: MealEntry) {
        viewModelScope.launch {
            removeQuietly(listOf(entry))
        }
    }

    // The latest move, paste, copy, or recurring meal logged or skipped. A newer one replaces it, so
    // only the last can be undone. Deletes are final and show nothing.
    private val _notice = MutableStateFlow<FoodLogNotice?>(null)
    internal val notice: StateFlow<FoodLogNotice?> = _notice.asStateFlow()

    // One action or undo at a time, so an undo can never run halfway through a newer action.
    private val logLock = Mutex()

    private suspend fun undoable(verb: String, action: suspend () -> FoodLogChange) = logLock.withLock {
        val change = action()
        if (change.size > 0) _notice.value = FoodLogNotice("${entryCount(change.size)} $verb", change)
    }

    // Also clears an older message, so its Undo can't act on food that was just deleted.
    private suspend fun removeQuietly(entries: List<MealEntry>) = logLock.withLock {
        mealEntryRepository.removeEntries(entries.map { it.id })
        _notice.value = null
    }

    internal fun undo(notice: FoodLogNotice) {
        val change = notice.undo ?: return
        viewModelScope.launch {
            logLock.withLock {
                if (_notice.value !== notice) return@launch
                _notice.value = try {
                    val kept = mealEntryRepository.undo(change)
                    if (kept > 0) FoodLogNotice("${entryCount(kept)} changed since, so left as is") else null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    FoodLogNotice("Couldn’t undo", change)
                }
            }
        }
    }

    internal fun dismissNotice(notice: FoodLogNotice) {
        _notice.compareAndSet(notice, null)
    }

    private val _copiedEntries = MutableStateFlow<List<MealEntry>>(emptyList())
    val copiedEntries = _copiedEntries.asStateFlow()

    fun copyEntries(entries: List<MealEntry>) {
        _copiedEntries.value = entries
    }

    private val _batchInProgress = MutableStateFlow(false)
    val batchInProgress = _batchInProgress.asStateFlow()

    fun pasteEntries(date: LocalDate, hour: Int?, onResult: (Boolean) -> Unit) {
        val copied = _copiedEntries.value
        if (copied.isEmpty()) return
        runBatch(onResult) {
            val pasted = copiesFor(copied, date, hour, System.currentTimeMillis())
            undoable("pasted") { mealEntryRepository.pasteEntries(pasted) }
            selectDate(date)
        }
    }

    // Copies a day's or an hour's entries straight to another day, at their original times.
    internal fun copyToDate(source: FoodLogCopySource, date: LocalDate, onResult: (Boolean) -> Unit) {
        if (source.entries.isEmpty() || date == source.date) return
        runBatch(onResult) {
            val copies = copiesFor(source.entries, date, hour = null, now = System.currentTimeMillis())
            undoable("copied") { mealEntryRepository.pasteEntries(copies) }
            selectDate(date)
        }
    }

    fun moveEntries(entries: List<MealEntry>, date: LocalDate, hour: Int?, onResult: (Boolean) -> Unit) {
        if (entries.isEmpty()) return
        runBatch(onResult) {
            undoable("moved") {
                mealEntryRepository.moveEntries(entries.map { it.id }, date.toString(), hour?.times(60))
            }
            selectDate(date)
        }
    }

    fun removeEntries(entries: List<MealEntry>, onResult: (Boolean) -> Unit) {
        if (entries.isEmpty()) return
        runBatch(onResult) {
            removeQuietly(entries)
        }
    }

    // Logs the whole meal at the rule's hour. Does nothing if a food went missing since the suggestion
    // was shown; it then changes to offer Repair.
    internal fun logRecurring(suggestion: RecurringSuggestion, onResult: (Boolean) -> Unit) {
        runBatch(onResult) {
            if (!isStillToday(suggestion)) return@runBatch
            val items = mealCartItems(mealTemplateRepository.getItems(suggestion.mealId), foodRepository::getFood)
                ?: return@runBatch
            val date = suggestion.date.toString()
            val entries = items.map { it.toMealEntry(date, suggestion.hour * 60) }
            undoable("logged") {
                mealEntryRepository.handleRecurring(HandledRecurring(suggestion.ruleId, date), entries)
            }
        }
    }

    internal fun skipRecurring(suggestion: RecurringSuggestion, onResult: (Boolean) -> Unit) {
        runBatch(onResult) {
            if (!isStillToday(suggestion)) return@runBatch
            logLock.withLock {
                val handled = HandledRecurring(suggestion.ruleId, suggestion.date.toString())
                val change = mealEntryRepository.handleRecurring(handled, emptyList())
                if (change.handled != null) _notice.value = FoodLogNotice("${suggestion.mealName} skipped today", change)
            }
        }
    }

    // A tap can land just after midnight, before the screen has moved on to the new day.
    private fun isStillToday(suggestion: RecurringSuggestion): Boolean {
        logDateStore.refreshToday(SelectedDayPolicy.WAIT)
        return suggestion.date == logDateStore.today.value
    }

    private fun runBatch(onResult: (Boolean) -> Unit, action: suspend () -> Unit) {
        if (_batchInProgress.value) return
        _batchInProgress.value = true
        viewModelScope.launch {
            val success = try {
                action()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                _batchInProgress.value = false
            }
            onResult(success)
        }
    }

    // Move a logged entry to a different hour block by dragging. We keep no minute precision (the log
    // groups by hour), so the entry snaps to the top of the target hour (minutes = 0). Same row id =
    // update in place; no-op if it's already in that hour.
    fun moveEntryToHour(entry: MealEntry, hour: Int) {
        val newMinutes = hour.coerceIn(0, 23) * 60
        if (entry.timeMinutes == newMinutes) return
        viewModelScope.launch {
            undoable("moved") { mealEntryRepository.moveEntries(listOf(entry.id), entry.date, newMinutes) }
        }
    }

    // Rescale an already-logged entry to a new amount (same id = update in place).
    fun updateEntryQuantity(entry: MealEntry, newQuantity: Double) {
        if (entry.quantity <= 0.0 || newQuantity <= 0.0) return
        val factor = newQuantity / entry.quantity
        viewModelScope.launch {
            mealEntryRepository.logEntry(
                entry.copy(
                    amount = entry.amount * factor,
                    quantity = newQuantity,
                    calories = entry.calories * factor,
                    proteinG = entry.proteinG * factor,
                    carbG = entry.carbG * factor,
                    fatG = entry.fatG * factor,
                    fiberG = entry.fiberG * factor,
                    sugarG = entry.sugarG * factor,
                    satFatG = entry.satFatG * factor,
                    sodiumMg = entry.sodiumMg * factor,
                    potassiumMg = entry.potassiumMg * factor,
                    cholesterolMg = entry.cholesterolMg * factor,
                    caffeineMg = entry.caffeineMg * factor,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MacTrackApplication
                MealLogViewModel(app.mealEntryRepository, app.goalRepository, app.cnfRepository, app.foodRepository, app.mealTemplateRepository, app.recipeRepository, app.logDateStore)
            }
        }
    }
}
