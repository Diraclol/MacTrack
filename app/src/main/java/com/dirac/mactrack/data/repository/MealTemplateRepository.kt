package com.dirac.mactrack.data.repository

import com.dirac.mactrack.data.dao.MealTemplateDao
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.NamedRecurringMeal
import com.dirac.mactrack.data.entity.RecurringMeal
import kotlinx.coroutines.flow.Flow

class MealTemplateRepository(private val dao: MealTemplateDao) {
    fun repairIds(): Flow<List<String>> = dao.repairIds()
    fun getTemplates(): Flow<List<MealTemplate>> = dao.getTemplates()
    suspend fun getTemplate(id: String): MealTemplate? = dao.getTemplate(id)
    suspend fun getItems(templateId: String): List<MealTemplateItem> = dao.getItems(templateId)

    suspend fun saveTemplate(name: String, items: List<Pair<String, Double>>) {
        // mealType stays null: it was added in DB v7 then dropped from the UI, kept as a dormant
        // column so the schema still matches. A meal is just a labeled batch of foods.
        val template = MealTemplate(name = name)
        dao.insertTemplate(template)
        items.forEach { (foodId, amount) ->
            dao.insertItem(MealTemplateItem(templateId = template.id, foodId = foodId, amount = amount))
        }
    }

    // Update an existing meal in place: keep the same row (id, createdAt), rename it, and replace its
    // items. insertTemplate uses REPLACE, so re-inserting the copied row updates it.
    suspend fun updateTemplate(id: String, name: String, items: List<Pair<String, Double>>) {
        val existing = dao.getTemplate(id) ?: return
        dao.replaceContents(
            existing.copy(name = name),
            items.map { (foodId, amount) ->
                MealTemplateItem(templateId = id, foodId = foodId, amount = amount)
            }
        )
    }

    suspend fun deleteTemplate(template: MealTemplate) = dao.deleteWithContents(template)

    fun getRecurring(): Flow<List<NamedRecurringMeal>> = dao.getRecurring()
    fun getRecurringFor(templateId: String): Flow<List<RecurringMeal>> = dao.getRecurringFor(templateId)
    suspend fun saveRecurring(rule: RecurringMeal) = dao.upsertRecurring(rule)
    suspend fun deleteRecurring(rule: RecurringMeal) = dao.deleteRecurring(rule)
}