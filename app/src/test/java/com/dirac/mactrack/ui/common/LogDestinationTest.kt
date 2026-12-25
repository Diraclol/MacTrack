package com.dirac.mactrack.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class LogDestinationTest {
    private val today = LocalDate.of(2026, 1, 1)

    private fun label(date: LocalDate, hour: Int?) = logDestinationLabel(date, hour, today, Locale.US)

    @Test
    fun namesTheDayAndChosenHour() {
        assertEquals("Today, Jan 1 · 3 PM", label(today, 15))
        assertEquals("Today, Jan 1 · 12 AM", label(today, 0))
        assertEquals("Fri, Jan 2 · 12 PM", label(today.plusDays(1), 12))
    }

    @Test
    fun missingHourIsNotShownAsAFixedTime() {
        assertEquals("Today, Jan 1 · Current time", label(today, null))
    }

    @Test
    fun yesterdayAndOtherYearsAreUnambiguous() {
        assertEquals("Yesterday, Dec 31 · 8 AM", label(today.minusDays(1), 8))
        assertEquals("Dec 25, 2025 · 8 AM", label(LocalDate.of(2025, 12, 25), 8))
    }
}
