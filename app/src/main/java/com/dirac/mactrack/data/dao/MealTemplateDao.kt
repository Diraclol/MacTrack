package com.dirac.mactrack.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.NamedRecurringMeal
import com.dirac.mactrack.data.entity.RecurringMeal
import kotlinx.coroutines.flow.Flow

@Dao
interface MealTemplateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: MealTemplate)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: MealTemplateItem)

    // An empty parent or even one unresolved food makes the whole item unsafe to log.
    @Query("""
        SELECT DISTINCT p.id FROM meal_templates p
        LEFT JOIN meal_template_items i ON i.templateId = p.id
        LEFT JOIN food_items f ON f.id = i.foodId
        WHERE f.id IS NULL
    """)
    fun repairIds(): Flow<List<String>>

    @Query("SELECT * FROM meal_templates ORDER BY name")
    fun getTemplates(): Flow<List<MealTemplate>>

    @Query("SELECT * FROM meal_templates WHERE id = :id")
    suspend fun getTemplate(id: String): MealTemplate?

    @Query("SELECT * FROM meal_template_items WHERE templateId = :templateId")
    suspend fun getItems(templateId: String): List<MealTemplateItem>

    @Query("SELECT * FROM meal_templates")
    suspend fun getAllTemplatesOnce(): List<MealTemplate>

    @Query("SELECT * FROM meal_template_items")
    suspend fun getAllItemsOnce(): List<MealTemplateItem>

    // Keep the original intact if a repair is interrupted during the rewrite.
    @Transaction
    suspend fun replaceContents(template: MealTemplate, rows: List<MealTemplateItem>) {
        insertTemplate(template)
        deleteItemsFor(template.id)
        rows.forEach { insertItem(it) }
    }

    @Delete
    suspend fun deleteTemplate(template: MealTemplate)

    @Query("DELETE FROM meal_template_items WHERE templateId = :templateId")
    suspend fun deleteItemsFor(templateId: String)

    // The meal, its foods and its repeat rules go together or not at all.
    @Transaction
    suspend fun deleteWithContents(template: MealTemplate) {
        deleteItemsFor(template.id)
        deleteRecurringFor(template.id)
        deleteTemplate(template)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurring(rule: RecurringMeal)

    @Delete
    suspend fun deleteRecurring(rule: RecurringMeal)

    @Query("DELETE FROM recurring_meals WHERE templateId = :templateId")
    suspend fun deleteRecurringFor(templateId: String)

    @Query("SELECT * FROM recurring_meals WHERE templateId = :templateId ORDER BY hour, id")
    fun getRecurringFor(templateId: String): Flow<List<RecurringMeal>>

    // The join leaves out a rule whose meal is gone.
    @Query(
        "SELECT r.*, t.name AS mealName FROM recurring_meals r " +
            "JOIN meal_templates t ON t.id = r.templateId ORDER BY r.hour, t.name, r.id"
    )
    fun getRecurring(): Flow<List<NamedRecurringMeal>>

    @Query("SELECT * FROM recurring_meals")
    suspend fun getAllRecurringOnce(): List<RecurringMeal>
}