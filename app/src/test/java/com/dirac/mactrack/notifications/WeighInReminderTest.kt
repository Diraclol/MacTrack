package com.dirac.mactrack.notifications

import com.dirac.mactrack.data.entity.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class WeighInReminderTest {
    private val zone = ZoneId.of("America/Toronto")
    private val eight = LocalTime.of(8, 0)
    private val today = LocalDate.of(2026, 12, 25)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): ZonedDateTime = date.atTime(hour, minute).atZone(zone)

    @Test
    fun alarmIsTodayBeforeTheTimeAndTomorrowFromThenOn() {
        assertEquals(at(today, 8), nextDailyAlarm(at(today, 7, 59), eight))
        assertEquals(at(today.plusDays(1), 8), nextDailyAlarm(at(today, 8), eight))
        assertEquals(at(today.plusDays(1), 8), nextDailyAlarm(at(today, 20), eight))
    }

    @Test
    fun alarmCrossesTheYear() {
        assertEquals(at(LocalDate.of(2027, 1, 1), 8), nextDailyAlarm(at(LocalDate.of(2026, 12, 31), 9), eight))
    }

    @Test
    fun alarmKeepsItsClockTimeWhenTheClocksChange() {
        val beforeSpringChange = at(LocalDate.of(2026, 3, 7), 8)
        val next = nextDailyAlarm(beforeSpringChange, eight)
        assertEquals(at(LocalDate.of(2026, 3, 8), 8), next)
        assertEquals(23 * 3600L, next.toEpochSecond() - beforeSpringChange.toEpochSecond())
    }

    @Test
    fun remindsOnlyWithoutAWeighInToday() {
        val yesterday = WeightEntry(date = "2026-12-24", weightKg = 70.0)
        assertTrue(needsWeighIn(emptyList(), today))
        assertTrue(needsWeighIn(listOf(yesterday), today))
        assertFalse(needsWeighIn(listOf(yesterday, WeightEntry(date = "2026-12-25", weightKg = 70.0)), today))
    }

    @Test
    fun anUnusableWeightFromAnOldBackupDoesNotCount() {
        assertTrue(needsWeighIn(listOf(WeightEntry(date = "2026-12-25", weightKg = 0.0)), today))
    }
}
