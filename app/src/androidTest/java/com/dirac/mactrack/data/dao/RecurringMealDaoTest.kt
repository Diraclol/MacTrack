package com.dirac.mactrack.data.dao

import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.RecurringMeal
import com.dirac.mactrack.data.repository.MealTemplateRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringMealDaoTest {
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val meals = MealTemplateRepository(database.mealTemplateDao())
    private val entries = database.mealEntryDao()
    private val breakfast = MealTemplate(id = "breakfast", name = "Breakfast")
    private val lunch = MealTemplate(id = "lunch", name = "Lunch")
    private val rule = RecurringMeal("rule", "breakfast", hour = 8, weekdays = 1)
    private val lunchRule = RecurringMeal("lunch-rule", "lunch", hour = 7, weekdays = 1)
    private val day = HandledRecurring("rule", "2026-05-04")
    private val food = List(2) {
        MealEntry(id = "food-$it", date = day.date, timeMinutes = 480, foodName = "Food $it", amount = 1.0,
            calories = 100.0, proteinG = 1.0, carbG = 2.0, fatG = 3.0, sourceType = "custom", sourceId = "f$it")
    }

    @Before
    fun seed() = runBlocking {
        database.mealTemplateDao().insertTemplate(breakfast)
        database.mealTemplateDao().insertTemplate(lunch)
        database.mealTemplateDao().insertItem(MealTemplateItem("i1", "breakfast", "f0", 1.0))
        database.mealTemplateDao().insertItem(MealTemplateItem("i2", "lunch", "f0", 1.0))
        meals.saveRecurring(rule)
        meals.saveRecurring(lunchRule)
    }

    @After
    fun close() = database.close()

    private suspend fun handledDate() = meals.getRecurringFor("breakfast").first().single().handledDate

    @Test
    fun rulesComeByHourWithTheirMealsNameAndWithoutOrphans() = runBlocking {
        meals.saveRecurring(RecurringMeal("orphan", "gone", hour = 1, weekdays = 127))
        assertEquals(
            listOf(lunchRule to "Lunch", rule to "Breakfast"),
            meals.getRecurring().first().map { it.rule to it.mealName }
        )
    }

    @Test
    fun deletingAMealDeletesItsRulesOnly() = runBlocking {
        meals.deleteTemplate(breakfast)
        assertEquals(listOf(lunchRule), database.mealTemplateDao().getAllRecurringOnce())
        assertEquals(listOf("i2"), database.mealTemplateDao().getAllItemsOnce().map { it.id })
        assertNull(meals.getTemplate("breakfast"))
    }

    @Test
    fun aMealDeleteThatFailsPartWayDeletesNothing() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE DELETE ON meal_templates BEGIN SELECT RAISE(ABORT, 'test failure'); END"
        )
        assertTrue(runCatching { meals.deleteTemplate(breakfast) }.exceptionOrNull() is SQLiteException)
        assertEquals(2, database.mealTemplateDao().getAllRecurringOnce().size)
        assertEquals(2, database.mealTemplateDao().getAllItemsOnce().size)
    }

    @Test
    fun editingAMealKeepsItsRules() = runBlocking {
        meals.updateTemplate("breakfast", "Brunch", listOf("f1" to 2.0))
        assertEquals("Brunch", meals.getRecurring().first().single { it.rule == rule }.mealName)
    }

    @Test
    fun loggingAtTheSameMomentLogsOnce() = runBlocking {
        val changes = List(8) { n ->
            async { entries.handleRecurring(day, food.map { it.copy(id = "$n-${it.id}") }) }
        }.awaitAll()
        assertEquals(1, changes.count { it.handled != null })
        assertEquals(2, entries.getAllOnce().size)
    }

    @Test
    fun undoRemovesTheMealAndSuggestsItAgain() = runBlocking {
        val change = entries.handleRecurring(day, food)
        assertEquals(food, entries.getForDate(day.date).first())
        assertEquals(day.date, handledDate())
        assertEquals(0, entries.undo(change))
        assertEquals(emptyList<MealEntry>(), entries.getAllOnce())
        assertNull(handledDate())
    }

    @Test
    fun aLogThatFailsPartWayAddsNothingAndKeepsTheSuggestion() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE INSERT ON meal_entries WHEN NEW.id = 'food-1' " +
                "BEGIN SELECT RAISE(ABORT, 'test failure'); END"
        )
        assertTrue(runCatching { entries.handleRecurring(day, food) }.exceptionOrNull() is SQLiteException)
        assertEquals(emptyList<MealEntry>(), entries.getAllOnce())
        assertNull(handledDate())
    }
}
