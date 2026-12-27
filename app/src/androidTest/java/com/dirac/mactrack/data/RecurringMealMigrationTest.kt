package com.dirac.mactrack.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dirac.mactrack.data.entity.RecurringMeal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringMealMigrationTest {
    private val inserts = listOf(
        "INSERT INTO food_items (id, name, brand, calories, proteinG, carbG, fatG, fiberG, sugarG, satFatG, sodiumMg, " +
            "potassiumMg, cholesterolMg, caffeineMg, servingSize, servingUnit, favorite, emoji, barcode) VALUES " +
            "('oats', 'Oats', 'Mill', 150.5, 5.1, 27.2, 3.3, 4.4, 1.5, 0.6, 2.7, 140.8, 0.9, 1.1, 40.0, 'g', 1, 'O', '0123')",
        "INSERT INTO goals VALUES ('goal', 2100.0, 145.0, 225.0, 68.0, 'custom', 1111)",
        "INSERT INTO meal_entries (id, date, timeMinutes, foodName, amount, quantity, unit, calories, proteinG, carbG, " +
            "fatG, fiberG, sugarG, satFatG, sodiumMg, potassiumMg, cholesterolMg, caffeineMg, createdAt, sourceType, " +
            "sourceId, unitLabel, updatedAt) VALUES " +
            "('entry', '2026-12-25', 487, 'Oats', 1.5, 60.0, 'g', 227.1, 7.9, 38.7, 4.05, 6.1, 0.6, 0.7, 3.3, 217.2, " +
            "0.1, 0.2, 1111, 'custom', 'oats', 'serving', 2222), " +
            "('quick', '2026-12-25', 700, 'Quick add', 1.0, 1.0, 'serving', 90.0, 1.0, 2.0, 3.0, 0.0, 0.0, 0.0, 0.0, " +
            "0.0, 0.0, 0.0, 3333, 'quick', NULL, NULL, 0)",
        "INSERT INTO weight_entries VALUES ('weight', '2026-12-25', 80.4, 4444)",
        "INSERT INTO user_profile VALUES (0, 'MALE', 30, 80.0, 180.0, 'MODERATE', 'MAINTAIN', 'MODERATE', 'MODERATE', 123, 20.0, 'Name')",
        "INSERT INTO meal_templates VALUES ('meal', 'Breakfast', 5555, NULL)",
        "INSERT INTO meal_template_items VALUES ('item', 'meal', 'oats', 1.5)",
        "INSERT INTO recipes VALUES ('recipe', 'Pie', 2.0, NULL, 'P', 6666)",
        "INSERT INTO recipe_ingredients VALUES ('ingredient', 'recipe', 'oats', 2.0)"
    )

    // Every value of every row, so any change at all shows up.
    private fun Cursor.dump(): List<String> = use {
        buildList { while (it.moveToNext()) add((0 until it.columnCount).joinToString("|") { i -> "${it.getColumnName(i)}=${it.getString(i)}" }) }
    }

    @Test
    fun migrationAddsTheTableAndKeepsEveryRow() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "recurring-migration-test.db"
        context.deleteDatabase(name)
        val path = context.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        val schema = InstrumentationRegistry.getInstrumentation().context.assets
            .open("schema-v9.json").bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        assertEquals(9, schema.getInt("version"))
        val entities = schema.getJSONArray("entities")
        val tables = List(entities.length()) { entities.getJSONObject(it).getString("tableName") }
        val before = SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            inserts.forEach(old::execSQL)
            old.version = 9
            tables.associateWith { old.rawQuery("SELECT * FROM `$it`", null).dump() }
        }
        assertEquals(emptyList<String>(), before.filterValues { it.isEmpty() }.keys.toList())

        // Opening runs the migration, and Room then checks every table against its entity.
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_9_10).build()
        try {
            val migrated = database.openHelper.writableDatabase
            assertEquals(10, migrated.version)
            assertEquals(before, tables.associateWith { migrated.query("SELECT * FROM `$it`").dump() })

            assertEquals(227.1, database.mealEntryDao().getById("entry")!!.calories, 0.0)
            assertEquals("Oats", database.foodItemDao().getAllOnce().single().name)
            assertEquals(80.4, database.weightEntryDao().getAllOnce().single().weightKg, 0.0)
            assertEquals(2100.0, database.goalDao().getAllOnce().single().calorieGoal, 0.0)

            val dao = database.mealTemplateDao()
            assertEquals(emptyList<RecurringMeal>(), dao.getAllRecurringOnce())
            val rule = RecurringMeal(id = "rule", templateId = "meal", hour = 8, weekdays = 5)
            dao.upsertRecurring(rule)
            val named = dao.getRecurring().first().single()
            assertEquals(rule to "Breakfast", named.rule to named.mealName)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
