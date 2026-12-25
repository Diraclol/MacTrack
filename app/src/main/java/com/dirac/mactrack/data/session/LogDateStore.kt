package com.dirac.mactrack.data.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

// In-memory session state: which day the food log is currently viewing / logging to. Not
// persisted (defaults to today on each app launch). The food log sets it via the day navigator;
// the log actions (cart, quick add, food detail) read it so new entries land on the viewed day.
//
// The app can stay open past midnight, so "today" is state too. While the selected day is simply
// today it follows today into the new day; a day the user picked stays put.
class LogDateStore(private val now: () -> LocalDate = LocalDate::now) {
    private val _today = MutableStateFlow(now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    private val _date = MutableStateFlow(_today.value)
    val date: StateFlow<LocalDate> = _date.asStateFlow()

    internal var followsToday = true
        private set

    // Restore both values before navigation applies the current screen's midnight policy.
    internal fun restore(day: LocalDate, following: Boolean) {
        _date.value = day
        followsToday = following
    }

    fun current(): LocalDate = _date.value

    fun set(d: LocalDate) {
        _date.value = d
        followsToday = d == _today.value
    }

    fun today() {
        _today.value = now()
        set(_today.value)
    }

    // Call when the clock may have reached a new day.
    fun refreshToday(selectedDay: SelectedDayPolicy) {
        _today.value = now()
        when (selectedDay) {
            SelectedDayPolicy.FOLLOW -> if (followsToday) _date.value = _today.value
            SelectedDayPolicy.KEEP -> followsToday = _date.value == _today.value
            SelectedDayPolicy.WAIT -> Unit
        }
    }
}

// What a new day does to the selected day while a given screen is open.
enum class SelectedDayPolicy {
    FOLLOW,  // move on with today
    KEEP,    // an add aimed at one hour of this day, e.g. 8 PM: stay on it from now on
    WAIT     // in the middle of something else: decide on the next screen
}
