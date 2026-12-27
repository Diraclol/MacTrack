package com.dirac.mactrack.ui.feature.today

import com.dirac.mactrack.data.entity.EVERY_DAY
import com.dirac.mactrack.data.entity.NamedRecurringMeal
import com.dirac.mactrack.data.entity.RecurringMeal
import com.dirac.mactrack.data.entity.weekdayBit
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.data.session.SelectedDayPolicy
import com.dirac.mactrack.ui.feature.meals.weekdaysLabel
import com.dirac.mactrack.ui.theme.WeekStart
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringSuggestionsTest {
    private val monday = LocalDate.of(2026, 5, 4)
    private val tuesday = monday.plusDays(1)
    private val monAndSun = weekdayBit(DayOfWeek.MONDAY) or weekdayBit(DayOfWeek.SUNDAY)
    private fun rule(weekdays: Int = EVERY_DAY, hour: Int = 8, handled: String? = null) =
        NamedRecurringMeal(RecurringMeal("r", "meal", hour, weekdays, handled), "Breakfast")
    private fun shown(day: LocalDate, rule: NamedRecurringMeal) = recurringSuggestions(day, day, listOf(rule), emptyList())

    @Test
    fun aRuleShowsOnlyOnItsWeekdays() {
        val days = (0L..6L).map { monday.plusDays(it) }.filter { shown(it, rule(monAndSun)).isNotEmpty() }
        assertEquals(listOf(monday, monday.plusDays(6)), days)
        assertEquals(EVERY_DAY, DayOfWeek.entries.sumOf(::weekdayBit))
        assertTrue(shown(monday, rule(weekdays = 0)).isEmpty())
    }

    @Test
    fun theSuggestionKeepsTheRulesHourAndMeal() {
        for (hour in listOf(0, 8, 23)) {
            assertEquals(
                listOf(RecurringSuggestion("r", "meal", "Breakfast", hour, monday, needsRepair = false)),
                shown(monday, rule(hour = hour))
            )
        }
    }

    @Test
    fun pastAndFutureDaysShowNothing() {
        for (viewed in listOf(monday.minusDays(7), monday.minusDays(1), tuesday)) {
            assertTrue(recurringSuggestions(viewed, monday, listOf(rule()), emptyList()).isEmpty())
        }
    }

    @Test
    fun aHandledRuleHidesForThatDayOnly() {
        val handled = rule(handled = "2026-05-04")
        assertTrue(shown(monday, handled).isEmpty())
        assertEquals(1, shown(tuesday, handled).size)
        assertEquals(1, shown(monday.plusDays(7), handled).size)
    }

    @Test
    fun midnightMovesOnToTheNewDaysRules() {
        var clock = monday
        val store = LogDateStore { clock }
        val mondayOnly = rule(weekdayBit(DayOfWeek.MONDAY))
        val daily = rule(handled = "2026-05-04")
        fun now(rule: NamedRecurringMeal) =
            recurringSuggestions(store.date.value, store.today.value, listOf(rule), emptyList()).size
        assertEquals(listOf(1, 0), listOf(now(mondayOnly), now(daily)))

        clock = tuesday
        // Still holding on to Monday: neither day's rules may show.
        store.refreshToday(SelectedDayPolicy.WAIT)
        assertEquals(listOf(0, 0), listOf(now(mondayOnly), now(daily)))
        store.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(listOf(0, 1), listOf(now(mondayOnly), now(daily)))
    }

    @Test
    fun onlyAnIncompleteMealNeedsRepair() {
        assertTrue(recurringSuggestions(monday, monday, listOf(rule()), listOf("meal")).single().needsRepair)
        assertFalse(recurringSuggestions(monday, monday, listOf(rule()), listOf("other")).single().needsRepair)
    }

    @Test
    fun daysReadInTheOrderOfTheUsersWeek() {
        assertEquals("Sun, Mon", weekdaysLabel(monAndSun, WeekStart.Sunday, Locale.US))
        assertEquals("Mon, Sun", weekdaysLabel(monAndSun, WeekStart.Monday, Locale.US))
        assertEquals("Every day", weekdaysLabel(EVERY_DAY, WeekStart.Monday, Locale.US))
    }
}
