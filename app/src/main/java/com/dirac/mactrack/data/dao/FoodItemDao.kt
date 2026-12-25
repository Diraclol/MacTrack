package com.dirac.mactrack.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dirac.mactrack.data.entity.FoodItem
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(foodItem: FoodItem)

    @Query("SELECT * FROM food_items ORDER BY name")
    fun getAll(): Flow<List<FoodItem>>

    @Query("SELECT * FROM food_items")
    suspend fun getAllOnce(): List<FoodItem>

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getById(id: String): FoodItem?

    @Query("SELECT * FROM food_items WHERE barcode = :barcode LIMIT 1")
    suspend fun findByBarcode(barcode: String): FoodItem?

    @Query("SELECT * FROM food_items WHERE favorite = 1 ORDER BY name")
    fun getFavorites(): Flow<List<FoodItem>>

    @Query("UPDATE food_items SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE food_items SET emoji = :emoji WHERE id = :id")
    suspend fun setEmoji(id: String, emoji: String?)

    // Match by parent ID so repeated ingredients count once and equal names stay separate.
    @Query("""
        SELECT name FROM recipes
        WHERE id IN (SELECT recipeId FROM recipe_ingredients WHERE foodId = :foodId)
        ORDER BY name, id
    """)
    suspend fun recipesUsing(foodId: String): List<String>

    @Query("""
        SELECT name FROM meal_templates
        WHERE id IN (SELECT templateId FROM meal_template_items WHERE foodId = :foodId)
        ORDER BY name, id
    """)
    suspend fun mealsUsing(foodId: String): List<String>

    @Transaction
    suspend fun deleteWithIngredients(foodItem: FoodItem) {
        removeRecipeIngredients(foodItem.id)
        removeMealItems(foodItem.id)
        delete(foodItem)
    }

    @Query("DELETE FROM recipe_ingredients WHERE foodId = :foodId")
    suspend fun removeRecipeIngredients(foodId: String)

    @Query("DELETE FROM meal_template_items WHERE foodId = :foodId")
    suspend fun removeMealItems(foodId: String)

    @Delete
    suspend fun delete(foodItem: FoodItem)
}
