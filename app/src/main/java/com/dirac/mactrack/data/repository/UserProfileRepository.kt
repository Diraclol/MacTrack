package com.dirac.mactrack.data.repository

import com.dirac.mactrack.data.dao.UserProfileDao
import com.dirac.mactrack.data.entity.UserProfile
import kotlinx.coroutines.flow.Flow

class UserProfileRepository(private val dao: UserProfileDao) {
    fun getProfile(): Flow<UserProfile?> = dao.getProfile()

    // Preserve optional profile details when reassessing goals. setName explicitly clears a name.
    suspend fun saveProfile(profile: UserProfile) {
        val existing = dao.getProfileOnce()
        dao.upsert(profile.copy(
            bodyFatPct = profile.bodyFatPct ?: existing?.bodyFatPct,
            name = profile.name?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.name
        ))
    }

    suspend fun setName(name: String?) = dao.setName(name?.trim()?.takeIf { it.isNotEmpty() })

    suspend fun setBodyFat(pct: Double?) = dao.setBodyFat(pct)
}
