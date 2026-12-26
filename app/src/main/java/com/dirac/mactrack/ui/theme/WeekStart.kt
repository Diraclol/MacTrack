package com.dirac.mactrack.ui.theme

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

// The first column of the Food Log week strip and the food logging calendar.
enum class WeekStart(val label: String, val firstDay: DayOfWeek) {
    Sunday("Sunday", DayOfWeek.SUNDAY),
    Monday("Monday", DayOfWeek.MONDAY);

    val days: List<DayOfWeek> get() = List(7) { firstDay.plus(it.toLong()) }

    fun startOfWeek(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(firstDay))

    // Empty cells before day 1, so it lands under its weekday column.
    fun leadingBlanks(month: YearMonth): Int = days.indexOf(month.atDay(1).dayOfWeek)
}
