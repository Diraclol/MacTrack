package com.dirac.mactrack.data.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.MealEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

// The same undo rules against real SQLite, with more rows than one query may name.
@RunWith(AndroidJUnit4::class)
class FoodLogUndoRoomTest {
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val dao = database.mealEntryDao()
    private val originals = List(1000) { i ->
        MealEntry(
            id = "entry-$i", date = "2026-12-25", timeMinutes = i, foodName = "Food $i", amount = 1.0 + i / 3.0,
            quantity = 60.1, unit = "g", calories = 227.1 / 7, proteinG = 7.9, carbG = 38.7, fatG = 4.05,
            fiberG = 6.1, sugarG = 0.6, satFatG = 0.7, sodiumMg = 3.3, potassiumMg = 217.2,
            cholesterolMg = 0.1, caffeineMg = 0.2, createdAt = 1111L + i, sourceType = "cnf",
            sourceId = "1234".takeIf { i % 2 == 0 }, unitLabel = "1/2 cup", updatedAt = 2222L + i
        )
    }
    private val ids = originals.map { it.id }

    @After
    fun close() = database.close()

    @Test
    fun deleteMoveAndPasteAreUndoneExactly() = runBlocking {
        dao.insertAll(originals)

        val deleted = dao.removeEntries(ids)
        assertEquals(emptyList<MealEntry>(), dao.getAllOnce())
        assertEquals(0, dao.undo(deleted))
        assertOriginals()

        val moved = dao.moveEntries(ids, "2026-12-31", 60, 9999)
        assertEquals(1000, dao.getAllOnce().count { it.date == "2026-12-31" && it.timeMinutes == 60 })
        assertEquals(0, dao.undo(moved))
        assertOriginals()

        val pasted = dao.addEntries(originals.map { it.copy(id = "copy-${it.id}") })
        assertEquals(2000, dao.getAllOnce().size)
        assertEquals(0, dao.undo(pasted))
        assertOriginals()
    }

    private suspend fun assertOriginals() =
        assertEquals(originals.associateBy { it.id }, dao.getAllOnce().associateBy { it.id })
}
