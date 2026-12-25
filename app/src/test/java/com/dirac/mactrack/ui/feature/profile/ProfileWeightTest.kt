package com.dirac.mactrack.ui.feature.profile

import com.dirac.mactrack.data.entity.UserProfile
import com.dirac.mactrack.data.entity.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileWeightTest {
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
        assertEquals(profile.copy(weightKg = 82.5), profile.withLatestWeight(weights))
    }

    @Test
    fun onboardingWeightIsKeptWithoutWeighIns() {
        assertEquals(profile, profile.withLatestWeight(emptyList()))
    }
}
