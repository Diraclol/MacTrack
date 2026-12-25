package com.dirac.mactrack.ui.feature.profile

import com.dirac.mactrack.data.entity.UserProfile
import com.dirac.mactrack.data.entity.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProfileWeightTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val profile = UserProfile(
        sex = "MALE", age = 30, weightKg = 90.0, heightCm = 180.0, activityLevel = "MODERATE",
        goalType = "MAINTAIN", proteinLevel = "MODERATE", fatLevel = "MODERATE"
    )

    @Test
    fun latestWeighInByDateReplacesTheOnboardingWeight() {
        // The 1 Dec entry is a backfill: logged last, but not the most recent weigh-in.
        val weights = listOf(
            WeightEntry(date = "2026-12-20", weightKg = 82.5, createdAt = 1),
            WeightEntry(date = "2026-12-01", weightKg = 86.0, createdAt = 2)
        )
        assertEquals(profile.copy(weightKg = 82.5), profile.withLatestWeight(weights, today))
    }

    @Test
    fun onlyValidWeighInsThroughTodayCanChangeGoals() {
        val valid = WeightEntry(date = "2026-12-18", weightKg = 78.5)
        val invalid = listOf(
            WeightEntry(date = "2026-12-19", weightKg = 19.99),
            WeightEntry(date = "2026-12-20", weightKg = 500.01),
            WeightEntry(date = "2026-12-20", weightKg = Double.NaN),
            WeightEntry(date = "2026-12-20", weightKg = Double.POSITIVE_INFINITY),
            WeightEntry(date = "2026-02-30", weightKg = 75.0),
            WeightEntry(date = "2026-12-21", weightKg = 80.0)
        )
        invalid.forEach {
            assertEquals(profile, profile.withLatestWeight(listOf(it), today))
        }
        assertEquals(78.5, profile.withLatestWeight(invalid + valid, today).weightKg, 0.0)
        assertEquals(80.0, profile.withLatestWeight(invalid + valid, today.plusDays(1)).weightKg, 0.0)
    }

    @Test
    fun limitsAreInclusive() {
        for (kg in listOf(20.0, 500.0)) {
            val entry = WeightEntry(date = today.toString(), weightKg = kg)
            assertEquals(kg, profile.withLatestWeight(listOf(entry), today).weightKg, 0.0)
        }
    }

    @Test
    fun onboardingWeightIsKeptWithoutWeighIns() {
        assertEquals(profile, profile.withLatestWeight(emptyList(), today))
    }
}
