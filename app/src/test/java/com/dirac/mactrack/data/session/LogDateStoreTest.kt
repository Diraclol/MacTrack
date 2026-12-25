package com.dirac.mactrack.data.session

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LogDateStoreTest {
    private val monday = LocalDate.of(2026, 5, 4)
    private val tuesday = monday.plusDays(1)
    private var clock = monday
    private val store = LogDateStore { clock }

    @Test
    fun restoredDraftKeepsItsDayForAnExplicitHourButOtherwiseFollowsToday() {
        clock = tuesday
        val restored = LogDateStore { clock }
        restored.restore(store.current(), store.followsToday)
        restored.refreshToday(SelectedDayPolicy.KEEP)
        assertEquals(monday, restored.current())

        restored.restore(store.current(), store.followsToday)
        restored.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(tuesday, restored.current())
    }

    @Test
    fun selectedDayFollowsTodayIntoTheNewDay() {
        clock = tuesday
        store.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(tuesday, store.today.value)
        assertEquals(tuesday, store.current())
    }

    @Test
    fun aDayTheUserPickedStaysPut() {
        val friday = monday.minusDays(3)
        store.set(friday)
        clock = tuesday
        store.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(tuesday, store.today.value)
        assertEquals(friday, store.current())
    }

    @Test
    fun anAddForAChosenHourKeepsItsDayAfterwardsToo() {
        clock = tuesday
        store.refreshToday(SelectedDayPolicy.KEEP)
        assertEquals(tuesday, store.today.value)
        assertEquals(monday, store.current())
        store.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(monday, store.current())
        store.today()
        assertEquals(tuesday, store.current())
    }

    @Test
    fun waitingMovesOnAtTheNextScreen() {
        clock = tuesday
        store.refreshToday(SelectedDayPolicy.WAIT)
        assertEquals(monday, store.current())
        store.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(tuesday, store.current())
    }

    @Test
    fun keepingOnTheSameDayDoesNotStopItFollowingLater() {
        store.refreshToday(SelectedDayPolicy.KEEP)
        clock = tuesday
        store.refreshToday(SelectedDayPolicy.FOLLOW)
        assertEquals(tuesday, store.current())
    }
}
