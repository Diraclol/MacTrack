package com.dirac.mactrack.data.dao

import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.repository.MealEntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodLogUndoTest {
    // Every column has its own value, so losing any one of them on the way back fails the test.
    private val oats = MealEntry(
        id = "oats", date = "2026-12-25", timeMinutes = 487, foodName = "Oats", amount = 1.5,
        quantity = 60.0, unit = "g", calories = 227.1, proteinG = 7.9, carbG = 38.7, fatG = 4.05,
        fiberG = 6.1, sugarG = 0.6, satFatG = 0.7, sodiumMg = 3.3, potassiumMg = 217.2,
        cholesterolMg = 0.1, caffeineMg = 0.2, createdAt = 1111, sourceType = "cnf",
        sourceId = "1234", unitLabel = "1/2 cup", updatedAt = 2222
    )
    private val soup = oats.copy(id = "soup", foodName = "Soup", timeMinutes = 725, sourceType = "recipe", sourceId = "r1")
    private val other = oats.copy(id = "other", foodName = "Other")

    private val dao = FakeDao(oats, soup, other)
    private val repository = MealEntryRepository(dao)

    @Test
    fun undoingADeleteRestoresTheExactRows() = runBlocking {
        val change = repository.removeEntries(listOf("oats", "soup"))
        assertEquals(setOf(other), dao.rowSet())

        assertEquals(0, repository.undo(change))
        assertEquals(setOf(oats, soup, other), dao.rowSet())
    }

    @Test
    fun undoingAMoveRestoresEachDateTimeAndTimestamp() = runBlocking {
        val change = repository.moveEntries(listOf("oats", "soup"), "2026-12-31", 60)
        assertEquals(setOf("2026-12-31" to 60), change.after.map { it.date to it.timeMinutes }.toSet())

        assertEquals(0, repository.undo(change))
        assertEquals(setOf(oats, soup, other), dao.rowSet())
    }

    @Test
    fun undoingAPasteRemovesOnlyTheCopies() = runBlocking {
        val change = repository.pasteEntries(listOf(oats.copy(id = "copy1"), soup.copy(id = "copy2")))
        assertEquals(5, dao.rowSet().size)

        assertEquals(0, repository.undo(change))
        assertEquals(setOf(oats, soup, other), dao.rowSet())
    }

    @Test
    fun undoingAMoveKeepsRowsEditedSinceAndRestoresTheRest() = runBlocking {
        val change = repository.moveEntries(listOf("oats", "soup"), "2026-12-31", 60)
        val edited = dao.rows.getValue("oats").copy(amount = 3.0, calories = 454.2, updatedAt = Long.MAX_VALUE)
        repository.logEntry(edited)

        assertEquals(1, repository.undo(change))
        assertEquals(setOf(edited, soup, other), dao.rowSet())
    }

    @Test
    fun undoingAMoveDoesNotBringBackARowDeletedSince() = runBlocking {
        val change = repository.moveEntries(listOf("oats"), "2026-12-31", 60)
        repository.removeEntries(listOf("oats"))

        assertEquals(1, repository.undo(change))
        assertEquals(setOf(soup, other), dao.rowSet())
    }

    @Test
    fun undoingAPasteKeepsACopyEditedSince() = runBlocking {
        val change = repository.pasteEntries(listOf(oats.copy(id = "copy1"), soup.copy(id = "copy2")))
        val edited = dao.rows.getValue("copy1").copy(amount = 3.0, updatedAt = 9999)
        repository.logEntry(edited)

        assertEquals(1, repository.undo(change))
        assertEquals(setOf(oats, soup, other, edited), dao.rowSet())
    }

    @Test
    fun undoingADeleteDoesNotReplaceARowThatExistsAgain() = runBlocking {
        val change = repository.removeEntries(listOf("oats"))
        val newer = oats.copy(amount = 9.0)
        repository.logEntry(newer)

        assertEquals(1, repository.undo(change))
        assertEquals(setOf(newer, soup, other), dao.rowSet())
    }

    @Test
    fun undoingTwiceChangesNothingMore() = runBlocking {
        val change = repository.moveEntries(listOf("oats"), "2026-12-31", null)
        repository.undo(change)

        assertEquals(0, repository.undo(change))
        assertEquals(setOf(oats, soup, other), dao.rowSet())
    }

    @Test
    fun actingOnMissingRowsLeavesNothingToUndo() = runBlocking {
        assertEquals(0, repository.removeEntries(listOf("gone")).size)
        assertEquals(0, repository.moveEntries(listOf("gone"), "2026-12-31", 60).size)
        assertTrue(dao.rowSet() == setOf(oats, soup, other))
    }

    private val monday = HandledRecurring("rule", "2026-05-04")
    private val meal = listOf(oats.copy(id = "m1"), soup.copy(id = "m2"))

    @Test
    fun aRecurringMealIsLoggedOncePerDayAndUndoSuggestsItAgain() = runBlocking {
        val change = repository.handleRecurring(monday, meal)
        assertEquals(setOf(oats, soup, other) + meal, dao.rowSet())
        assertEquals("2026-05-04", dao.handled["rule"])

        val again = repository.handleRecurring(monday, meal.map { it.copy(id = "again-${it.id}") })
        assertEquals(0, again.size)
        assertEquals(null, again.handled)
        assertEquals(5, dao.rowSet().size)

        assertEquals(0, repository.undo(change))
        assertEquals(setOf(oats, soup, other), dao.rowSet())
        assertEquals(null, dao.handled["rule"])
    }

    @Test
    fun undoKeepsTheSuggestionHiddenWhilePartOfTheMealStaysLogged() = runBlocking {
        val change = repository.handleRecurring(monday, meal)
        repository.logEntry(meal.first().copy(amount = 9.0))

        assertEquals(1, repository.undo(change))
        assertEquals("2026-05-04", dao.handled["rule"])
    }

    @Test
    fun aSkipAddsNoFoodAndCanBeUndone() = runBlocking {
        val change = repository.handleRecurring(monday, emptyList())
        assertEquals(setOf(oats, soup, other), dao.rowSet())
        assertEquals("2026-05-04", dao.handled["rule"])
        repository.undo(change)
        assertEquals(null, dao.handled["rule"])
    }

    @Test
    fun undoingYesterdaysLogLeavesTodayHandled() = runBlocking {
        val yesterday = repository.handleRecurring(monday, meal)
        repository.handleRecurring(monday.copy(date = "2026-05-05"), emptyList())
        repository.undo(yesterday)
        assertEquals("2026-05-05", dao.handled["rule"])
    }

    @Test
    fun aDeletedRuleLogsNothing() = runBlocking {
        assertEquals(0, repository.handleRecurring(HandledRecurring("gone", "2026-05-04"), meal).size)
        assertEquals(setOf(oats, soup, other), dao.rowSet())
    }
}

// Runs the DAO's real removal, move, paste and undo code over a map instead of SQLite.
private class FakeDao(vararg entries: MealEntry) : MealEntryDao {
    val rows = entries.associateBy { it.id }.toMutableMap()
    fun rowSet() = rows.values.toSet()

    override suspend fun insert(entry: MealEntry) { rows[entry.id] = entry }
    override suspend fun insertAll(entries: List<MealEntry>) = entries.forEach { rows[it.id] = it }
    override suspend fun getById(id: String) = rows[id]
    override suspend fun getByIds(ids: List<String>) = ids.mapNotNull { rows[it] }
    override suspend fun getAllOnce() = rows.values.toList()
    override suspend fun deleteAll(entries: List<MealEntry>) = entries.forEach { rows.remove(it.id) }
    override suspend fun updateEntryPlacement(ids: List<String>, date: String, timeMinutes: Int?, updatedAt: Long) =
        ids.forEach { id ->
            rows.computeIfPresent(id) { _, row ->
                row.copy(date = date, timeMinutes = timeMinutes ?: row.timeMinutes, updatedAt = updatedAt)
            }
        }

    // Which day each repeat rule was handled; a rule that isn't here doesn't exist.
    val handled = mutableMapOf<String, String?>("rule" to null)
    override suspend fun markRecurringHandled(ruleId: String, date: String): Int {
        if (ruleId !in handled || handled[ruleId] == date) return 0
        handled[ruleId] = date
        return 1
    }
    override suspend fun clearRecurringHandled(ruleId: String, date: String) {
        if (handled[ruleId] == date) handled[ruleId] = null
    }

    override fun getForDate(date: String): Flow<List<MealEntry>> = emptyFlow()
    override fun getLoggedDates(since: String): Flow<List<String>> = emptyFlow()
    override fun getEntriesSince(since: String): Flow<List<MealEntry>> = emptyFlow()
    override fun getDailyTotals(since: String, until: String?): Flow<List<DailyTotals>> = emptyFlow()
    override fun getRecentDistinct(limit: Int): Flow<List<MealEntry>> = emptyFlow()
    override fun getGoToFoods(fromDate: String, throughDate: String, startMinute: Int, endMinute: Int): Flow<List<MealEntry>> =
        emptyFlow()
}
