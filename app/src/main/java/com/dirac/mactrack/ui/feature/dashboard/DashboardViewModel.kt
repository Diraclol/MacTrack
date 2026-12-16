package com.dirac.mactrack.ui.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.data.dao.DailyTotals
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.WeightEntry
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.WeightRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

internal data class DashboardIntakeDay(val date: LocalDate, val intake: DailyTotals?, val goal: Goal?)

// Rolling 7-day daily average of the tracked micronutrients (same "days with a log" denominator).
data class NutrientAvg(
    val sodiumMg: Double,
    val potassiumMg: Double,
    val fiberG: Double,
    val caffeineMg: Double,
    val days: Int
)

class DashboardViewModel(
    goalRepository: GoalRepository,
    mealEntryRepository: MealEntryRepository,
    weightRepository: WeightRepository
) : ViewModel() {

    // All weigh-ins (oldest -> newest), for the optional dashboard weight-trend card.
    val weights: StateFlow<List<WeightEntry>> = weightRepository.getAllWeights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val todayDate = LocalDate.now()
    private val today: String = todayDate.toString()
    private val since: String = todayDate.minusDays(29).toString()
    private val week = List(7) { todayDate.minusDays(6L - it) }
    internal val weeklyIntake: StateFlow<List<DashboardIntakeDay>> =
        combine(
            mealEntryRepository.getDailyTotals(week.first().toString(), todayDate.plusDays(1).toString()),
            combine(week.map(goalRepository::getGoalForDate)) { it.toList() }
        ) { totals, goals ->
            val intakeByDate = totals.associateBy { it.date }
            week.mapIndexed { index, date -> DashboardIntakeDay(date, intakeByDate[date.toString()], goals[index]) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goal: StateFlow<Goal?> = goalRepository.getLatestGoal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val todayEntries: StateFlow<List<MealEntry>> = mealEntryRepository.getEntriesForDate(today)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val loggedDates: StateFlow<List<String>> = mealEntryRepository.getLoggedDates(since)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Micronutrient 7-day average. getDailyTotals only sums cals/macros, so this reads the raw
    // entries since 6 days ago and averages per logged day (a day is a query, not a stored total).
    val weeklyNutrientAvg: StateFlow<NutrientAvg> =
        mealEntryRepository.getEntriesSince(LocalDate.now().minusDays(6).toString())
            .map { history ->
                val entries = history.filter { it.date <= today }
                val byDay = entries.groupBy { it.date }
                val n = byDay.size.coerceAtLeast(1)
                NutrientAvg(
                    sodiumMg = entries.sumOf { it.sodiumMg } / n,
                    potassiumMg = entries.sumOf { it.potassiumMg } / n,
                    fiberG = entries.sumOf { it.fiberG } / n,
                    caffeineMg = entries.sumOf { it.caffeineMg } / n,
                    days = byDay.size
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NutrientAvg(0.0, 0.0, 0.0, 0.0, 0))

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MacTrackApplication
                DashboardViewModel(app.goalRepository, app.mealEntryRepository, app.weightRepository)
            }
        }
    }
}
