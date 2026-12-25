package com.dirac.mactrack.ui.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.data.entity.UserProfile
import com.dirac.mactrack.data.entity.WeightEntry
import com.dirac.mactrack.data.repository.UserProfileRepository
import com.dirac.mactrack.data.repository.WeightRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

// The stored profile weight is the one typed in at onboarding; once there are weigh-ins, the most
// recent one is the current weight.
internal fun UserProfile.withLatestWeight(weights: List<WeightEntry>, today: LocalDate): UserProfile =
    weights.filter { it.isUsableOn(today) }.maxByOrNull { it.date }?.let { copy(weightKg = it.weightKg) } ?: this

class ProfileViewModel(
    private val repository: UserProfileRepository,
    weightRepository: WeightRepository,
    today: StateFlow<LocalDate>
) : ViewModel() {

    val profile: StateFlow<UserProfile?> = combine(
        repository.getProfile(), weightRepository.getAllWeights(), today
    ) { profile, weights, day -> profile?.withLatestWeight(weights, day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setName(name: String) {
        viewModelScope.launch { repository.setName(name) }
    }

    fun setBodyFat(pct: Double?) {
        viewModelScope.launch { repository.setBodyFat(pct) }
    }

    fun saveProfile(
        sex: String,
        age: Int,
        weightKg: Double,
        heightCm: Double,
        activityLevel: String,
        goalType: String,
        proteinLevel: String,
        fatLevel: String,
        name: String? = null
    ) {
        viewModelScope.launch {
            repository.saveProfile(
                UserProfile(
                    sex = sex,
                    age = age,
                    weightKg = weightKg,
                    heightCm = heightCm,
                    activityLevel = activityLevel,
                    goalType = goalType,
                    proteinLevel = proteinLevel,
                    fatLevel = fatLevel,
                    name = name
                )
            )
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MacTrackApplication
                ProfileViewModel(app.userProfileRepository, app.weightRepository, app.logDateStore.today)
            }
        }
    }
}
