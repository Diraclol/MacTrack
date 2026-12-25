package com.dirac.mactrack.ui.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun hourLabel(hour: Int): String {
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    val ampm = if (hour < 12) "AM" else "PM"
    return "$h12 $ampm"
}

// Says where a new food will be logged, e.g. "Today, Dec 25 · 3 PM". Without a chosen hour the entry
// takes the clock time when Log is tapped, so this says "Current time" instead of naming an hour that
// could be out of date by then. The date is always spelled out, so the label is still correct if the
// screen stays open past midnight.
internal fun logDestinationLabel(
    date: LocalDate,
    hour: Int?,
    today: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault()
): String {
    fun format(pattern: String) = date.format(DateTimeFormatter.ofPattern(pattern, locale))
    val day = when {
        date == today -> "Today, ${format("MMM d")}"
        date == today.minusDays(1) -> "Yesterday, ${format("MMM d")}"
        date.year == today.year -> format("EEE, MMM d")
        else -> format("MMM d, yyyy")
    }
    return "$day · ${hour?.let(::hourLabel) ?: "Current time"}"
}
