package com.dirac.mactrack.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class WeekStartTest {
    private val sunday = LocalDate.of(2026, 12, 27)

    @Test
    fun sundayWeeksRunSundayToSaturday() {
        assertEquals(sunday, WeekStart.Sunday.startOfWeek(sunday))
        assertEquals(sunday, WeekStart.Sunday.startOfWeek(sunday.plusDays(6)))
        assertEquals(sunday.minusDays(7), WeekStart.Sunday.startOfWeek(sunday.minusDays(1)))
        assertEquals(DayOfWeek.SUNDAY, WeekStart.Sunday.days.first())
        assertEquals(DayOfWeek.SATURDAY, WeekStart.Sunday.days.last())
    }

    @Test
    fun mondayWeeksEndOnSunday() {
        val monday = sunday.minusDays(6)
        assertEquals(monday, WeekStart.Monday.startOfWeek(monday))
        assertEquals(monday, WeekStart.Monday.startOfWeek(sunday))
        assertEquals(sunday.plusDays(1), WeekStart.Monday.startOfWeek(sunday.plusDays(1)))
        assertEquals(DayOfWeek.MONDAY, WeekStart.Monday.days.first())
        assertEquals(DayOfWeek.SUNDAY, WeekStart.Monday.days.last())
    }

    @Test
    fun calendarPadsDayOneUnderItsWeekday() {
        val startsOnSunday = YearMonth.of(2026, 11)
        assertEquals(0, WeekStart.Sunday.leadingBlanks(startsOnSunday))
        assertEquals(6, WeekStart.Monday.leadingBlanks(startsOnSunday))

        val startsOnMonday = YearMonth.of(2026, 6)
        assertEquals(1, WeekStart.Sunday.leadingBlanks(startsOnMonday))
        assertEquals(0, WeekStart.Monday.leadingBlanks(startsOnMonday))
    }
}
