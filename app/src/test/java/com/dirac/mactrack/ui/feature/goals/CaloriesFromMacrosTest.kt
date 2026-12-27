package com.dirac.mactrack.ui.feature.goals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaloriesFromMacrosTest {
    @Test
    fun proteinAndCarbsAreFourPerGramAndFatIsNine() {
        assertEquals("1990", caloriesFromMacros("140", "200", "70"))
        assertEquals("552", caloriesFromMacros("137,5", "0.4", ""))
    }

    @Test
    fun anUnreadableMacroGivesNoCalories() {
        assertNull(caloriesFromMacros("-5", "200", "70"))
    }
}
