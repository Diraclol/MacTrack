package com.dirac.mactrack.data.repository

import com.dirac.mactrack.data.dao.DailyTotals
import com.dirac.mactrack.data.dao.FoodLogChange
import com.dirac.mactrack.data.dao.HandledRecurring
import com.dirac.mactrack.data.dao.MealEntryDao
import com.dirac.mactrack.data.entity.MealEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class MealEntryRepository(private val mealEntryDao: MealEntryDao) {
    fun getEntriesForDate(date: String): Flow<List<MealEntry>> = mealEntryDao.getForDate(date)
    fun getLoggedDates(since: String): Flow<List<String>> = mealEntryDao.getLoggedDates(since)
    fun getDailyTotals(since: String, until: String? = null): Flow<List<DailyTotals>> =
        mealEntryDao.getDailyTotals(since, until)
    fun getEntriesSince(since: String): Flow<List<MealEntry>> = mealEntryDao.getEntriesSince(since)
    suspend fun logEntry(entry: MealEntry) = mealEntryDao.insert(entry)
    suspend fun logEntries(entries: List<MealEntry>) = mealEntryDao.insertAll(entries)
    suspend fun getEntry(id: String): MealEntry? = mealEntryDao.getById(id)
    fun getRecentDistinct(limit: Int): Flow<List<MealEntry>> = mealEntryDao.getRecentDistinct(limit)
    // The most recent log of every food, keyed by sourceType and sourceId. LIMIT -1 means no limit.
    fun getLastLogged(): Flow<Map<Pair<String, String>, MealEntry>> =
        mealEntryDao.getRecentDistinct(-1).map { entries ->
            entries.associateBy { it.sourceType to it.sourceId.orEmpty() }
        }
    fun getGoToFoods(date: LocalDate, hour: Int): Flow<List<MealEntry>> =
        mealEntryDao.getGoToFoods(date.minusDays(29).toString(), date.toString(), hour * 60, (hour + 1) * 60)
    suspend fun removeEntries(ids: List<String>): FoodLogChange = mealEntryDao.removeEntries(ids)
    suspend fun pasteEntries(entries: List<MealEntry>): FoodLogChange = mealEntryDao.addEntries(entries)
    suspend fun handleRecurring(handled: HandledRecurring, entries: List<MealEntry>): FoodLogChange =
        mealEntryDao.handleRecurring(handled, entries)
    suspend fun undo(change: FoodLogChange): Int = mealEntryDao.undo(change)
    suspend fun moveEntries(ids: List<String>, date: String, timeMinutes: Int?): FoodLogChange =
        mealEntryDao.moveEntries(ids, date, timeMinutes, System.currentTimeMillis())
}
