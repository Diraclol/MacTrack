package com.dirac.mactrack.ui.navigation

import com.dirac.mactrack.data.session.SelectedDayPolicy.FOLLOW
import com.dirac.mactrack.data.session.SelectedDayPolicy.KEEP
import com.dirac.mactrack.data.session.SelectedDayPolicy.WAIT
import org.junit.Assert.assertEquals
import org.junit.Test

class SelectedDayPolicyTest {
    private val search = "food_search?picker={picker}&hour={hour}"
    private val detail = "food_detail/{source}/{id}?hour={hour}"

    @Test
    fun tabsAndAddsWithoutAnHourFollow() {
        assertEquals(FOLLOW, selectedDayPolicy(Destination.FOOD_LOG.route, null, null, null))
        assertEquals(FOLLOW, selectedDayPolicy(search, -1, null, ""))
        assertEquals(FOLLOW, selectedDayPolicy(detail, -1, "cnf", null))
    }

    @Test
    fun addsForAChosenHourKeepTheirDay() {
        assertEquals(KEEP, selectedDayPolicy(search, 20, null, ""))
        assertEquals(KEEP, selectedDayPolicy(detail, 0, "cnf", null))
    }

    @Test
    fun otherScreensWait() {
        assertEquals(WAIT, selectedDayPolicy(detail, -1, "entry", null))
        assertEquals(WAIT, selectedDayPolicy(search, -1, null, "recipe"))
        assertEquals(WAIT, selectedDayPolicy("create_food?barcode={barcode}", null, null, null))
    }
}
