package com.dirac.mactrack.ui.feature.foodsearch

import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.Recipe
import com.dirac.mactrack.data.entity.RecipeIngredient
import com.dirac.mactrack.data.food.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FitSuggestionsTest {
    private val goal = macros(2000.0, 150.0, 200.0, 70.0)
    private val left = macros(400.0, 60.0, 20.0, 10.0)

    private fun macros(kcal: Double, p: Double, c: Double, f: Double) =
        Nutrients.ZERO.copy(kcal = kcal, protein = p, carb = c, fat = f)

    private fun item(name: String, portion: Nutrients, kind: FitKind = FitKind.FOOD, id: String = name) =
        FitSuggestion(kind, id, name, portion, line = "")

    private fun ranked(vararg items: FitSuggestion, remaining: Nutrients = left, goal: Nutrients = this.goal) =
        rankFits(goal, remaining, items.toList()).map { it.id }

    @Test
    fun closestPortionComesFirst() {
        val chicken = item("Chicken", macros(330.0, 62.0, 0.0, 7.0))
        val yogurt = item("Yogurt", macros(120.0, 20.0, 8.0, 0.0))
        assertEquals(listOf("Chicken", "Yogurt"), ranked(yogurt, chicken))
    }

    @Test
    fun goingOverCostsMoreThanFallingShortByTheSameAmount() {
        val over = item("Over", left.copy(kcal = 500.0))
        val under = item("Under", left.copy(kcal = 300.0))
        assertEquals(listOf("Under", "Over"), ranked(over, under))
        // Every macro follows the same rule, not only calories.
        val fatOver = item("Fat over", left.copy(fat = 15.0))
        val fatUnder = item("Fat under", left.copy(fat = 5.0))
        assertEquals(listOf("Fat under", "Fat over"), ranked(fatOver, fatUnder))
    }

    @Test
    fun portionWorseThanEatingNothingIsLeftOut() {
        val rice = item("Rice", macros(260.0, 5.0, 56.0, 1.0))
        val pizza = item("Pizza", macros(900.0, 35.0, 100.0, 38.0))
        assertEquals(emptyList<String>(), ranked(rice, pizza))
    }

    @Test
    fun macroAlreadyOverItsTargetPrefersFoodWithoutIt() {
        val noFatLeft = left.copy(fat = -8.0)
        val lean = item("Lean", macros(250.0, 45.0, 10.0, 1.0))
        val fatty = item("Fatty", macros(250.0, 45.0, 10.0, 9.0))
        assertEquals("Lean", ranked(fatty, lean, remaining = noFatLeft).first())
    }

    @Test
    fun nothingIsSuggestedWithoutAGoalOrWithAlmostNothingLeft() {
        val snack = item("Snack", macros(40.0, 5.0, 2.0, 1.0))
        assertEquals(emptyList<String>(), ranked(snack, goal = goal.copy(kcal = 0.0)))
        assertEquals(emptyList<String>(), ranked(snack, remaining = left.copy(kcal = 49.9)))
        assertEquals(emptyList<String>(), ranked(snack, remaining = left.copy(kcal = -200.0)))
        assertEquals(emptyList<String>(), ranked(snack, remaining = left.copy(kcal = Double.NaN)))
        assertEquals(listOf("Snack"), ranked(snack, remaining = left.copy(kcal = 50.0)))
    }

    @Test
    fun unusableValuesAreIgnored() {
        val good = item("Good", macros(300.0, 40.0, 15.0, 6.0))
        assertEquals(
            listOf("Good"),
            ranked(
                item("Zero", macros(0.0, 40.0, 15.0, 6.0)),
                item("Negative", macros(300.0, -1.0, 15.0, 6.0)),
                item("NaN", macros(300.0, 40.0, Double.NaN, 6.0)),
                item("Infinite", macros(Double.POSITIVE_INFINITY, 40.0, 15.0, 6.0)),
                good
            )
        )
    }

    @Test
    fun macroWithoutATargetIsNotScored() {
        val caloriesOnly = macros(2000.0, 0.0, 0.0, 0.0)
        val remaining = macros(400.0, -80.0, -90.0, -30.0)
        val close = item("Close", macros(390.0, 10.0, 60.0, 12.0))
        val far = item("Far", macros(200.0, 0.0, 0.0, 0.0))
        assertEquals(listOf("Close", "Far"), ranked(far, close, remaining = remaining, goal = caloriesOnly))
    }

    @Test
    fun equalScoresUseNameThenKindThenIdWhateverTheInputOrder() {
        val same = macros(300.0, 40.0, 15.0, 6.0)
        val items = listOf(
            item("apple", same, id = "1"), item("Banana", same, FitKind.FOOD, "2"),
            item("banana", same, FitKind.FOOD, "3"), item("Banana", same, FitKind.MEAL, "0")
        )
        val expected = listOf("1", "2", "3", "0")
        assertEquals(expected, rankFits(goal, left, items).map { it.id })
        assertEquals(expected, rankFits(goal, left, items.reversed()).map { it.id })
    }

    @Test
    fun listStopsAtFive() {
        val items = (1..8).map { item("Food $it", macros(300.0, 40.0, 15.0, 6.0)) }
        assertEquals((1..5).map { "Food $it" }, rankFits(goal, left, items).map { it.id })
    }

    private fun food(id: String, kcal: Double = 152.0, favorite: Boolean = false) = FoodItem(
        id = id, name = "Oats", calories = kcal, proteinG = 5.2, carbG = 26.8, fatG = 2.8,
        servingSize = 40.0, servingUnit = "g", favorite = favorite
    )

    @Test
    fun foodPortionIsTheOnePlusAdds() {
        val serving = checkNotNull(foodFit(food("oats"), null))
        assertEquals("152 cal · 5P 27C 3F · per 40 g", serving.line)
        assertEquals(152.0, serving.portion.kcal, 1e-9)

        val grams = checkNotNull(foodFit(food("oats"), emptyMap()))
        assertEquals("380 cal · 13P 67C 7F · per 100 g", grams.line)
        assertEquals(380.0, grams.portion.kcal, 1e-9)

        val last = MealEntry(
            date = "2026-05-01", timeMinutes = 0, foodName = "Oats", amount = 2.0, calories = 304.0,
            proteinG = 0.0, carbG = 0.0, fatG = 0.0, sourceType = "custom", sourceId = "oats", unitLabel = "serving"
        )
        val repeated = checkNotNull(foodFit(food("oats"), mapOf(("custom" to "oats") to last)))
        assertEquals("Last 2 serving · 304 cal · 10P 54C 6F", repeated.line)
        assertEquals(304.0, repeated.portion.kcal, 1e-9)
    }

    @Test
    fun importedCommonFoodCountsOnlyWhenHearted() {
        assertNull(foodFit(food("cnf_12"), null))
        assertNotNull(foodFit(food("cnf_12", favorite = true), null))
        assertNull(foodFit(food("empty", kcal = 0.0), null))
    }

    @Test
    fun mealAddsUpItsFoodsAndNeedsAllOfThem() {
        val meal = MealTemplate(id = "m", name = "Breakfast")
        val foods = mapOf("a" to food("a"), "b" to food("b", kcal = 100.0))
        fun part(id: String, amount: Double) = MealTemplateItem(templateId = "m", foodId = id, amount = amount)

        val fit = checkNotNull(mealFit(meal, listOf(part("a", 2.0), part("b", 0.5)), foods))
        assertEquals(354.0, fit.portion.kcal, 1e-9)
        assertEquals("354 cal · 13P 67C 7F · whole meal", fit.line)
        assertNull(mealFit(meal, listOf(part("a", 1.0), part("gone", 1.0)), foods))
        assertNull(mealFit(meal, emptyList(), foods))
    }

    @Test
    fun recipeUsesOneServingAndNeedsAllIngredients() {
        val recipe = Recipe(id = "r", name = "Granola", makesServings = 4.0)
        fun part(id: String) = RecipeIngredient(recipeId = "r", foodId = id, amount = 8.0)

        val fit = checkNotNull(recipeFit(recipe, listOf(part("a")), mapOf("a" to food("a"))))
        assertEquals("304 cal · 10P 54C 6F · per serving", fit.line)
        assertNull(recipeFit(recipe, listOf(part("a"), part("gone")), mapOf("a" to food("a"))))
        assertNull(recipeFit(recipe, emptyList(), emptyMap()))
    }
}
