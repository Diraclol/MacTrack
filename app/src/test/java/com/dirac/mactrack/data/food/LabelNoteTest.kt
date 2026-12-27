package com.dirac.mactrack.data.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelNoteTest {
    private fun note(
        kcal: Double?, protein: Double? = 0.0, carb: Double? = 0.0, fat: Double? = 0.0,
        fiber: Double? = null, alcoholic: Boolean = false
    ) = labelNote(kcal, protein, carb, fat, fiber, alcoholic)

    @Test
    fun matchingLabelHasNoNote() {
        assertNull(note(539.0, protein = 6.3, carb = 57.5, fat = 30.9, fiber = 0.0))
        assertNull(note(0.0))
    }

    @Test
    fun gapMustExceedTwentyKcal() {
        // 40 kcal of macros: 60 stated is exactly 20 over (33%), 60.5 is just past it.
        assertNull(note(60.0, carb = 10.0))
        assertEquals(LabelNote.CaloriesDisagree, note(60.5, carb = 10.0))
    }

    @Test
    fun gapMustAlsoExceedTwentyPercentOfStatedCalories() {
        // 400 kcal of macros: 500 stated is exactly 20% over, 501 is just past it.
        assertNull(note(500.0, carb = 100.0))
        assertEquals(LabelNote.CaloriesDisagree, note(501.0, carb = 100.0))
    }

    @Test
    fun understatedCaloriesAreNotedToo() {
        // 480 kcal of macros against 400 stated is exactly 20%.
        assertNull(note(400.0, carb = 120.0))
        assertEquals(LabelNote.CaloriesDisagree, note(399.0, carb = 120.0))
        assertEquals(LabelNote.CaloriesDisagree, note(0.0, carb = 50.0))
    }

    @Test
    fun fibreMayContributeFromZeroToSixKcalPerGram() {
        // Fibre inside the carbs and worth nothing: 40 g carbs, 30 of them fibre, 40 kcal.
        assertNull(note(40.0, carb = 40.0, fiber = 30.0))
        assertEquals(LabelNote.CaloriesDisagree, note(40.0, carb = 40.0, fiber = null))
        // Fibre listed apart from the carbs and worth up to 6: 40 + 180 = 220.
        assertNull(note(220.0, carb = 10.0, fiber = 30.0))
        assertEquals(LabelNote.CaloriesDisagree, note(276.0, carb = 10.0, fiber = 30.0))
    }

    @Test
    fun alcoholIsNotCompared() {
        assertNull(note(231.0, alcoholic = true))
        assertEquals(LabelNote.CaloriesDisagree, note(231.0, alcoholic = false))
    }

    @Test
    fun missingCaloriesGetTheirOwnNote() {
        assertEquals(LabelNote.NoCalories, note(null, protein = 10.0, carb = 10.0, fat = 10.0))
        assertEquals(LabelNote.NoCalories, note(null, null, null, null))
    }

    @Test
    fun missingMacrosAreNotCompared() {
        assertNull(note(400.0, protein = null, carb = 10.0, fat = 10.0))
        assertNull(note(400.0, protein = 10.0, carb = null, fat = 10.0))
        assertNull(note(400.0, protein = 10.0, carb = 10.0, fat = null))
    }
}
