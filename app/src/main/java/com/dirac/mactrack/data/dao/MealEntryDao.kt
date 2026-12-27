package com.dirac.mactrack.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dirac.mactrack.data.entity.MealEntry
import kotlinx.coroutines.flow.Flow

// Per-day summed macros (a day is a query, not a stored total). Column names must match the
// SELECT aliases in getDailyTotals so Room can map the rows.
data class DailyTotals(
    val date: String,
    val calories: Double,
    val proteinG: Double,
    val carbG: Double,
    val fatG: Double
)

@Dao
interface MealEntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MealEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MealEntry>)

    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY timeMinutes, createdAt")
    fun getForDate(date: String): Flow<List<MealEntry>>

    @Query("SELECT DISTINCT date FROM meal_entries WHERE date >= :since")
    fun getLoggedDates(since: String): Flow<List<String>>

    @Query("SELECT * FROM meal_entries WHERE date >= :since ORDER BY date")
    fun getEntriesSince(since: String): Flow<List<MealEntry>>

    @Query(
        "SELECT date, SUM(calories) AS calories, SUM(proteinG) AS proteinG, " +
            "SUM(carbG) AS carbG, SUM(fatG) AS fatG FROM meal_entries " +
            "WHERE date >= :since AND (:until IS NULL OR date < :until) GROUP BY date ORDER BY date"
    )
    fun getDailyTotals(since: String, until: String? = null): Flow<List<DailyTotals>>

    @Query("SELECT * FROM meal_entries WHERE id = :id")
    suspend fun getById(id: String): MealEntry?

    @Query("SELECT * FROM meal_entries WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<MealEntry>

    @Query("SELECT * FROM meal_entries")
    suspend fun getAllOnce(): List<MealEntry>

    // The most-recent log of each distinct re-openable food (has provenance), newest first.
    // SQLite returns the MAX(createdAt) row's columns for each group.
    @Query(
        "SELECT * FROM meal_entries WHERE sourceId IS NOT NULL " +
            "GROUP BY sourceType, sourceId ORDER BY MAX(createdAt) DESC LIMIT :limit"
    )
    fun getRecentDistinct(limit: Int): Flow<List<MealEntry>>

    @Query(
        """
        WITH hour_entries AS (
            SELECT * FROM meal_entries
            WHERE date BETWEEN :fromDate AND :throughDate
                AND timeMinutes >= :startMinute AND timeMinutes < :endMinute
                AND sourceId IS NOT NULL
                AND sourceType IN ('cnf', 'custom', 'branded', 'recipe')
        ),
        ranked_foods AS (
            SELECT sourceType, sourceId, COUNT(*) AS frequency
            FROM hour_entries
            GROUP BY sourceType, sourceId
        )
        SELECT entry.* FROM ranked_foods AS food
        JOIN meal_entries AS entry ON entry.id = (
            SELECT candidate.id FROM hour_entries AS candidate
            WHERE candidate.sourceType = food.sourceType AND candidate.sourceId = food.sourceId
            ORDER BY candidate.date DESC, candidate.timeMinutes DESC, candidate.createdAt DESC, candidate.id DESC
            LIMIT 1
        )
        ORDER BY food.frequency DESC, entry.date DESC, entry.timeMinutes DESC, entry.createdAt DESC, entry.id DESC
        LIMIT 3
        """
    )
    fun getGoToFoods(fromDate: String, throughDate: String, startMinute: Int, endMinute: Int): Flow<List<MealEntry>>

    @Delete
    suspend fun deleteAll(entries: List<MealEntry>)

    @Query(
        "UPDATE meal_entries SET date = :date, timeMinutes = COALESCE(:timeMinutes, timeMinutes), " +
            "updatedAt = :updatedAt WHERE id IN (:ids)"
    )
    suspend fun updateEntryPlacement(ids: List<String>, date: String, timeMinutes: Int?, updatedAt: Long)

    // Stay below SQLite's parameter limit even for a large selection.
    suspend fun getAllByIds(ids: List<String>): List<MealEntry> = ids.chunked(900).flatMap { getByIds(it) }

    // The next three each report the exact rows they changed, so the action can be undone.
    @Transaction
    suspend fun moveEntries(ids: List<String>, date: String, timeMinutes: Int?, updatedAt: Long): FoodLogChange {
        val before = getAllByIds(ids)
        ids.chunked(900).forEach { updateEntryPlacement(it, date, timeMinutes, updatedAt) }
        return FoodLogChange(before, getAllByIds(ids))
    }

    @Transaction
    suspend fun removeEntries(ids: List<String>): FoodLogChange {
        val before = getAllByIds(ids)
        deleteAll(before)
        return FoodLogChange(before, emptyList())
    }

    @Transaction
    suspend fun addEntries(entries: List<MealEntry>): FoodLogChange {
        insertAll(entries)
        return FoodLogChange(emptyList(), getAllByIds(entries.map { it.id }))
    }

    // These touch only a repeat rule's handled day. They live here so that logging a recurring meal
    // and hiding its suggestion are one transaction. Returns 0 if it was already handled that day.
    @Query(
        "UPDATE recurring_meals SET handledDate = :date " +
            "WHERE id = :ruleId AND (handledDate IS NULL OR handledDate != :date)"
    )
    suspend fun markRecurringHandled(ruleId: String, date: String): Int

    @Query("UPDATE recurring_meals SET handledDate = NULL WHERE id = :ruleId AND handledDate = :date")
    suspend fun clearRecurringHandled(ruleId: String, date: String)

    // Logs a recurring meal once for the day, or skips it when there are no entries. A second call for
    // the same day, or one for a deleted rule, changes nothing.
    @Transaction
    suspend fun handleRecurring(handled: HandledRecurring, entries: List<MealEntry>): FoodLogChange {
        if (markRecurringHandled(handled.ruleId, handled.date) == 0) return FoodLogChange(emptyList(), emptyList())
        insertAll(entries)
        return FoodLogChange(emptyList(), getAllByIds(entries.map { it.id }), handled)
    }

    // Returns how many rows were kept because they changed after the action.
    @Transaction
    suspend fun undo(change: FoodLogChange): Int {
        val ids = (change.before + change.after).map { it.id }.distinct()
        val plan = undoPlan(change, getAllByIds(ids))
        insertAll(plan.restore)
        deleteAll(plan.remove)
        // If some of the meal stays logged, suggesting it again would invite logging it twice.
        change.handled?.takeIf { plan.kept == 0 }?.let { clearRecurringHandled(it.ruleId, it.date) }
        return plan.kept
    }
}
