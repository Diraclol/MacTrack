package com.dirac.mactrack.ui.feature.more

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LogStatsTest {
    private val newYearsEve = LocalDate.of(2026, 12, 31)

    @Test
    fun plannedDaysCountOnlyOnceTheyArrive() {
        val dates = listOf("2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02")

        assertEquals(LogStats(2, 2, 2), computeStats(dates, newYearsEve))
        assertEquals(LogStats(3, 3, 3), computeStats(dates, newYearsEve.plusDays(1)))
    }

    @Test
    fun onlyPlannedDaysGiveNoStreak() {
        assertEquals(LogStats(0, 0, 0), computeStats(listOf("2027-01-01", "2027-01-02"), newYearsEve))
    }

    @Test
    fun pastLongestStreakAndYesterdaysActiveStreakAreKept() {
        val dates = listOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-30", "2027-01-05")

        assertEquals(LogStats(1, 3, 4), computeStats(dates, newYearsEve))
    }
}
