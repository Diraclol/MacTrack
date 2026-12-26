package com.dirac.mactrack.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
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
}