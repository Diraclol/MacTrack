package com.dirac.mactrack.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.data.repository.ThemeRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalTime

class ThemeViewModel(private val repository: ThemeRepository) : ViewModel() {
    val mode: StateFlow<ThemeMode> = repository.mode
    fun setMode(mode: ThemeMode) = repository.setMode(mode)

    val startScreen: StateFlow<StartScreen> = repository.startScreen
    fun setStartScreen(startScreen: StartScreen) = repository.setStartScreen(startScreen)

    val avatar: StateFlow<String> = repository.avatar
    fun setAvatar(emoji: String) = repository.setAvatar(emoji)

    val avatarPhotoPath: StateFlow<String?> = repository.avatarPhotoPath
    fun setAvatarPhoto(path: String) = repository.setAvatarPhoto(path)
    fun clearAvatarPhoto() = repository.clearAvatarPhoto()

    val nutrientOrder: StateFlow<List<String>> = repository.nutrientOrder
    fun setNutrientOrder(order: List<String>) = repository.setNutrientOrder(order)

    val showEmptyLogHours: StateFlow<Boolean> = repository.showEmptyLogHours
    fun setShowEmptyLogHours(show: Boolean) = repository.setShowEmptyLogHours(show)

    val showLogNutrients: StateFlow<Boolean> = repository.showLogNutrients
    fun setShowLogNutrients(show: Boolean) = repository.setShowLogNutrients(show)

    val foodLogTotalsMode: StateFlow<FoodLogTotalsMode> = repository.foodLogTotalsMode
    fun setFoodLogTotalsMode(mode: FoodLogTotalsMode) = repository.setFoodLogTotalsMode(mode)

    val weekStart: StateFlow<WeekStart> = repository.weekStart
    fun setWeekStart(weekStart: WeekStart) = repository.setWeekStart(weekStart)

    val favoriteUnits: StateFlow<List<String>> = repository.favoriteUnits
    fun setFavoriteUnits(units: List<String>) = repository.setFavoriteUnits(units)

    val gramsFirst: StateFlow<Boolean> = repository.gramsFirst
    fun setGramsFirst(enabled: Boolean) = repository.setGramsFirst(enabled)

    val reminderEnabled: StateFlow<Boolean> = repository.reminderEnabled
    fun setReminderEnabled(enabled: Boolean) = repository.setReminderEnabled(enabled)

    val weighInReminderEnabled: StateFlow<Boolean> = repository.weighInReminderEnabled
    fun setWeighInReminderEnabled(enabled: Boolean) = repository.setWeighInReminderEnabled(enabled)

    val weighInReminderTime: StateFlow<LocalTime> = repository.weighInReminderTime
    fun setWeighInReminderTime(time: LocalTime) = repository.setWeighInReminderTime(time)

    val aiEnabled: StateFlow<Boolean> = repository.aiEnabled
    fun setAiEnabled(enabled: Boolean) = repository.setAiEnabled(enabled)

    internal val dashboardLayout = repository.dashboardLayout
    internal fun setDashboardLayout(layout: DashboardLayout) = repository.setDashboardLayout(layout)

    val foodLayout: StateFlow<FoodLayoutSettings> = repository.foodLayout
    fun setFoodLayout(settings: FoodLayoutSettings) = repository.setFoodLayout(settings)

    val dashboardWeightGraph: StateFlow<Boolean> = dashboardLayout
        .map { DashboardSection.Weight !in it.hidden }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSection.Weight !in dashboardLayout.value.hidden)
    fun setDashboardWeightGraph(enabled: Boolean) = repository.setDashboardWeightGraph(enabled)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MacTrackApplication
                ThemeViewModel(app.themeRepository)
            }
        }
    }
}
