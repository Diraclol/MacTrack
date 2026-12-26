package com.dirac.mactrack.ui.feature.today

import com.dirac.mactrack.data.entity.MealEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditableRecipeTest {
    private val entry = MealEntry(
        date = "2026-12-25", timeMinutes = 720, foodName = "Chili", amount = 1.0,
        calories = 400.0, proteinG = 30.0, carbG = 40.0, fatG = 10.0,
        sourceType = "recipe", sourceId = "chili"
    )

    @Test
    fun aLoggedRecipeThatStillExistsCanBeEdited() {
        assertEquals("chili", editableRecipeId(entry, setOf("soup", "chili")))
    }

    @Test
    fun aDeletedRecipeCannotBeEdited() {
        assertNull(editableRecipeId(entry, setOf("soup")))
        assertNull(editableRecipeId(entry.copy(sourceId = null), setOf("chili")))
    }

    @Test
    fun anotherSourceWithTheSameIdIsNotARecipe() {
        assertNull(editableRecipeId(entry.copy(sourceType = "custom"), setOf("chili")))
    }
}
