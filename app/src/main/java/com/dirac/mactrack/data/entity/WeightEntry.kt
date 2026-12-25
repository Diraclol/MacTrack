package com.dirac.mactrack.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

@Entity(tableName = "weight_entries")
data class WeightEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: String,          // ISO date, e.g. "2026-08-22"
    val weightKg: Double,
    val createdAt: Long = System.currentTimeMillis()
) {
    // Older backups may contain invalid dates or values. Keep the rows available in History.
    fun isUsableOn(today: LocalDate): Boolean {
        if (!isValidWeightKg(weightKg)) return false
        return try {
            !LocalDate.parse(date).isAfter(today)
        } catch (_: DateTimeParseException) {
            false
        }
    }
}

// Input limits to catch typos, shared by onboarding and the weight log.
internal fun isValidWeightKg(kg: Double): Boolean = kg in 20.0..500.0
