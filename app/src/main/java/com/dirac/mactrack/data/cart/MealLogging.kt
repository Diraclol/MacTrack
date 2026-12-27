package com.dirac.mactrack.data.cart

import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.food.foodItemDetail

// Every food in a saved meal, each at the meal's recorded servings. Null when the meal is empty or
// any food is missing, so a partial meal is never logged.
suspend fun mealCartItems(items: List<MealTemplateItem>, getFood: suspend (String) -> FoodItem?): List<CartItem>? {
    if (items.isEmpty()) return null
    return items.map { item ->
        val food = getFood(item.foodId) ?: return null
        val detail = foodItemDetail(food)
        val unit = detail.units.find { it.label == detail.defaultUnitLabel }
            ?: detail.units.firstOrNull() ?: return null
        detail.toCartItem(item.amount, unit, "custom", food.id)
    }
}

// The frozen food log row for a queued food.
fun CartItem.toMealEntry(date: String, timeMinutes: Int) = MealEntry(
    id = id, date = date, timeMinutes = timeMinutes, foodName = name,
    amount = amount, quantity = quantity, unit = unit,
    calories = nutrients.kcal, proteinG = nutrients.protein, carbG = nutrients.carb, fatG = nutrients.fat,
    fiberG = nutrients.fiber, sugarG = nutrients.sugar, satFatG = nutrients.satFat,
    sodiumMg = nutrients.sodium, potassiumMg = nutrients.potassium, cholesterolMg = nutrients.cholesterol,
    caffeineMg = nutrients.caffeine,
    sourceType = sourceType, sourceId = sourceId, unitLabel = unitLabel,
    updatedAt = System.currentTimeMillis()
)
