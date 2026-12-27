package com.dirac.mactrack.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.RecurringMeal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringMealBackupTest {
    private fun open() =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val source = open()
    private val target = open()
    private val meal = MealTemplate(id = "meal", name = "Breakfast", createdAt = 1)
    private val item = MealTemplateItem("item", "meal", "oats", 1.5)
    private val rules = setOf(
        RecurringMeal("fresh", "meal", hour = 8, weekdays = 31),
        RecurringMeal("handled", "meal", hour = 23, weekdays = 64, handledDate = "2026-05-04")
    )

    @Before
    fun seed() = runBlocking {
        source.foodItemDao().upsert(FoodItem(id = "oats", name = "Oats", calories = 150.0, proteinG = 5.0, carbG = 27.0, fatG = 3.0))
        val dao = source.mealTemplateDao()
        dao.insertTemplate(meal)
        dao.insertItem(item)
        rules.forEach { dao.upsertRecurring(it) }
    }

    @After
    fun close() {
        source.close()
        target.close()
    }

    @Test
    fun rulesSurviveARoundTrip() = runBlocking {
        val json = BackupManager(source).exportJson()
        assertEquals(10, JSONObject(json).getInt("schemaVersion"))
        BackupManager(target).importJson(json)
        assertEquals(rules, target.mealTemplateDao().getAllRecurringOnce().toSet())
    }

    @Test
    fun anOldBackupWithoutRulesStillImports() = runBlocking {
        val old = JSONObject(BackupManager(source).exportJson()).apply {
            put("schemaVersion", 9)
            remove("recurringMeals")
        }
        val summary = BackupManager(target).importJson(old.toString())
        assertEquals(1, summary.templates)
        assertEquals(listOf(item), target.mealTemplateDao().getAllItemsOnce())
        assertEquals(emptyList<RecurringMeal>(), target.mealTemplateDao().getAllRecurringOnce())
        // Merging one into a database that has rules leaves them alone.
        BackupManager(source).importJson(old.toString())
        assertEquals(rules, source.mealTemplateDao().getAllRecurringOnce().toSet())
    }

    @Test
    fun rulesThatCannotWorkAreLeftOut() = runBlocking {
        val root = JSONObject(BackupManager(source).exportJson())
        fun rule(id: String, meal: String, hour: Int, weekdays: Int) =
            JSONObject().put("id", id).put("templateId", meal).put("hour", hour).put("weekdays", weekdays)
        root.put("recurringMeals", JSONArray(listOf(
            rule("orphan", "gone", 8, 1), rule("hour", "meal", 24, 1), rule("days", "meal", 8, 0), rule("good", "meal", 8, 1)
        )))
        BackupManager(target).importJson(root.toString())
        assertEquals(listOf("good"), target.mealTemplateDao().getRecurring().first().map { it.rule.id })
        assertEquals(listOf("good"), target.mealTemplateDao().getAllRecurringOnce().map { it.id })
    }
}
