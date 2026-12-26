package com.dirac.mactrack.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.dirac.mactrack.data.entity.Recipe
import com.dirac.mactrack.data.entity.RecipeIngredient
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: Recipe)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredient(ingredient: RecipeIngredient)

    // An empty parent or even one unresolved food makes the whole item unsafe to log.
    @Query("""
        SELECT DISTINCT p.id FROM recipes p
        LEFT JOIN recipe_ingredients i ON i.recipeId = p.id
        LEFT JOIN food_items f ON f.id = i.foodId
        WHERE f.id IS NULL
    """)
    fun repairIds(): Flow<List<String>>

    @Query("SELECT * FROM recipes ORDER BY name")
    fun getRecipes(): Flow<List<Recipe>>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getRecipe(id: String): Recipe?

    @Query("SELECT * FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun getIngredients(recipeId: String): List<RecipeIngredient>

    @Query("SELECT * FROM recipes")
    suspend fun getAllRecipesOnce(): List<Recipe>

    @Query("SELECT * FROM recipe_ingredients")
    suspend fun getAllIngredientsOnce(): List<RecipeIngredient>

    // Keep the original intact if a repair is interrupted during the rewrite.
    @Transaction
    suspend fun replaceContents(recipe: Recipe, rows: List<RecipeIngredient>) {
        insertRecipe(recipe)
        deleteIngredientsFor(recipe.id)
        rows.forEach { insertIngredient(it) }
    }

    @Delete
    suspend fun deleteRecipe(recipe: Recipe)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsFor(recipeId: String)
}
