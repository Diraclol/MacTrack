package com.dirac.mactrack.data.dao

import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.ui.feature.today.copiesFor
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun aCopyAddsToTheTargetDayAndUndoRemovesOnlyTheCopies() = runBlocking {
        dao.insertAll(originals)
        val alreadyThere = originals.first().copy(id = "already-there", date = "2026-12-31")
        dao.insert(alreadyThere)

        val copied = dao.addEntries(copiesFor(originals, LocalDate.parse("2026-12-31"), hour = null, now = 9999))
        assertEquals(1000, copied.size)
        val target = dao.getForDate("2026-12-31").first()
        assertEquals(1001, target.size)
        assertEquals(
            originals.map { it.copy(id = "", date = "2026-12-31", createdAt = 9999, updatedAt = 9999) },
            (target - alreadyThere).map { it.copy(id = "") }
        )
        assertEquals(originals, dao.getForDate("2026-12-25").first())

        assertEquals(0, dao.undo(copied))
        assertEquals((originals + alreadyThere).toSet(), dao.getAllOnce().toSet())
    }

    // One bad row must leave none of the copies behind.
    @Test
    fun aCopyThatFailsPartWayAddsNothing() = runBlocking {
        dao.insertAll(originals)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_last BEFORE INSERT ON meal_entries WHEN NEW.foodName = 'Food 999' " +
                "BEGIN SELECT RAISE(ABORT, 'test failure'); END"
        )
        val result = runCatching {
            dao.addEntries(copiesFor(originals, LocalDate.parse("2026-12-31"), hour = null, now = 9999))
        }
        assertTrue(result.exceptionOrNull() is SQLiteException)
        assertOriginals()
    }

    private suspend fun assertOriginals() =
        assertEquals(originals.associateBy { it.id }, dao.getAllOnce().associateBy { it.id })
}
