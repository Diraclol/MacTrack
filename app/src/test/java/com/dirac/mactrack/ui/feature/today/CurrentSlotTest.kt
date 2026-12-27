package com.dirac.mactrack.ui.feature.today

import com.dirac.mactrack.data.session.LogDateStore
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class CurrentSlotTest {
    private val friday = LocalDate.of(2026, 12, 25)

    @Test
    fun nowIsTodayAtTheCurrentHourWhileAnotherDayIsViewed() {
        val store = LogDateStore { friday }
        val viewed = friday.minusDays(3)
        store.set(viewed)

        assertEquals(LogSlot(friday, 14), store.currentSlot { LocalTime.of(14, 59) })
        assertEquals(viewed, store.current())
    }

    @Test
    fun justAfterMidnightNowUsesTheNewDayAndKeepsTheViewedDay() {
        var clock = friday
        val store = LogDateStore { clock }
        clock = friday.plusDays(1)

        assertEquals(LogSlot(friday.plusDays(1), 0), store.currentSlot { LocalTime.of(0, 0, 5) })
        assertEquals(friday, store.current())
    }
}
