package com.dirac.mactrack.ui.feature.foodsearch

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.Recipe
import com.dirac.mactrack.data.entity.RecipeIngredient
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.foodItemDetail
import com.dirac.mactrack.data.food.recipeDetail
import com.dirac.mactrack.data.food.withGramsFirst
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Locale
import kotlin.math.roundToInt

internal enum class FitKind { FOOD, MEAL, RECIPE }

// One portion of something the user saved. `food` is set only for FOOD, whose row also has a heart.
internal data class FitSuggestion(
    val kind: FitKind,
    val id: String,
    val name: String,
    val portion: Nutrients,
    val line: String,
    val emoji: String? = null,
    val food: FoodItem? = null
)

private const val MAX_SUGGESTIONS = 5
private const val MIN_CALORIES_LEFT = 50.0
private const val OVER_WEIGHT = 4.0

/**
 * The saved items whose single portion leaves the day closest to its targets, best first.
 *
 * Each of calories, protein, carbs and fat is scored as the distance between the portion and what is
 * left, divided by that day's goal so grams and calories compare fairly, then squared so one big miss
 * is worse than several small ones. Going over counts four times as much as falling short by the same
 * amount. The four parts are added up and the lowest total wins.
 *
 * An item is left out if eating nothing would score at least as well, so a portion far too big for
 * what is left is never offered. A macro whose goal is zero has no target and is not scored.
 * Equal scores are ordered by name, then kind, then id, so the list never shuffles by itself.
 */
internal fun rankFits(
    goal: Nutrients,
    remaining: Nutrients,
    items: List<FitSuggestion>,
    limit: Int = MAX_SUGGESTIONS
): List<FitSuggestion> {
    if (!(goal.kcal > 0.0) || !(remaining.kcal >= MIN_CALORIES_LEFT)) return emptyList()
    val skipped = fitScore(goal, remaining, Nutrients.ZERO)
    return items.filter { it.portion.isUsable() }
        .map { it to fitScore(goal, remaining, it.portion) }
        .filter { (_, score) -> score < skipped }
        .sortedWith(
            compareBy<Pair<FitSuggestion, Double>> { it.second }
                .thenBy { it.first.name.lowercase(Locale.ROOT) }
                .thenBy { it.first.kind }
                .thenBy { it.first.id }
        )
        .take(limit)
        .map { it.first }
}

private fun fitScore(goal: Nutrients, remaining: Nutrients, portion: Nutrients): Double {
    fun part(target: Double, left: Double, eaten: Double): Double {
        if (!(target > 0.0)) return 0.0
        val miss = (eaten - left) / target
        return miss * miss * if (miss > 0.0) OVER_WEIGHT else 1.0
    }
    return part(goal.kcal, remaining.kcal, portion.kcal) +
        part(goal.protein, remaining.protein, portion.protein) +
        part(goal.carb, remaining.carb, portion.carb) +
        part(goal.fat, remaining.fat, portion.fat)
}

private fun Nutrients.isUsable() =
    kcal > 0.0 && listOf(kcal, protein, carb, fat).all { it.isFinite() && it >= 0.0 }

private fun fitLine(n: Nutrients, portion: String) =
    "${n.kcal.roundToInt()} cal · ${n.protein.roundToInt()}P ${n.carb.roundToInt()}C ${n.fat.roundToInt()}F · $portion"

// Null for a Canadian Nutrient File food that was only copied in as an ingredient. A heart makes it the user's.
// The portion matches what "+" adds, so it follows "Show grams first" (lastLogged is null when that is off).
internal fun foodFit(food: FoodItem, lastLogged: Map<Pair<String, String>, MealEntry>?): FitSuggestion? {
    if (food.id.startsWith("cnf_") && !food.favorite) return null
    val serving = foodItemDetail(food)
    val start = lastLogged?.let { serving.withGramsFirst(it["custom" to food.id]) } ?: serving
    val portion = start.units.first { it.label == start.defaultUnitLabel }.per * start.defaultAmount
    if (!portion.isUsable()) return null
    val line = gramsFirstLine(lastLogged, "custom", food.id) { serving }
        ?: fitLine(portion, "per ${servingText(food.servingSize)} ${food.servingUnit}")
    return FitSuggestion(FitKind.FOOD, food.id, food.name, portion, line, food.emoji, food)
}

// Null when the meal is empty, or a food in it is missing or has unusable values.
internal fun mealFit(meal: MealTemplate, items: List<MealTemplateItem>, foods: Map<String, FoodItem>): FitSuggestion? {
    if (items.isEmpty()) return null
    val total = items.fold(Nutrients.ZERO) { sum, item ->
        val food = foods[item.foodId] ?: return null
        sum + foodItemDetail(food).units.first().per * item.amount
    }
    if (!total.isUsable()) return null
    return FitSuggestion(FitKind.MEAL, meal.id, meal.name, total, fitLine(total, "whole meal"), "🍱")
}

internal fun recipeFit(recipe: Recipe, ingredients: List<RecipeIngredient>, foods: Map<String, FoodItem>): FitSuggestion? {
    val serving = recipeDetail(recipe, ingredients, foods)?.units?.first()?.per ?: return null
    if (!serving.isUsable()) return null
    return FitSuggestion(FitKind.RECIPE, recipe.id, recipe.name, serving, fitLine(serving, "per serving"), recipe.emoji)
}

// repairIds() is only a signal here: it emits again whenever an ingredient table changes.
internal fun fitCandidates(
    foodRepository: FoodRepository,
    mealRepository: MealTemplateRepository,
    recipeRepository: RecipeRepository,
    lastLogged: Flow<Map<Pair<String, String>, MealEntry>?>
): Flow<List<FitSuggestion>> {
    val foods = combine(foodRepository.getAllFoods(), lastLogged) { all, last -> all.mapNotNull { foodFit(it, last) } }
    val meals = combine(
        mealRepository.getTemplates(), foodRepository.getAllFoods(), mealRepository.repairIds()
    ) { all, saved, _ ->
        val byId = saved.associateBy { it.id }
        all.mapNotNull { mealFit(it, mealRepository.getItems(it.id), byId) }
    }
    val recipes = combine(
        recipeRepository.getRecipes(), foodRepository.getAllFoods(), recipeRepository.repairIds()
    ) { all, saved, _ ->
        val byId = saved.associateBy { it.id }
        all.mapNotNull { recipeFit(it, recipeRepository.getIngredients(it.id), byId) }
    }
    return combine(foods, meals, recipes) { f, m, r -> f + m + r }
}

// Each row does what the same item does on its own tab: a meal has only "+", and a recipe always opens.
internal fun LazyListScope.fitSuggestionRows(
    suggestions: List<FitSuggestion>,
    onOpenFood: (String, String) -> Unit,
    viewModel: UnifiedSearchViewModel
) {
    if (suggestions.isEmpty()) return
    item { SectionLabel("Fits what's left") }
    items(suggestions, key = { "fit_${it.kind}_${it.id}" }) { fit ->
        when (fit.kind) {
            FitKind.FOOD -> FoodRow(
                name = fit.name, line = fit.line,
                onOpen = { onOpenFood("custom", fit.id) },
                onAdd = { viewModel.addToCart("custom", fit.id) },
                favorite = fit.food?.favorite,
                onToggleFavorite = { fit.food?.let(viewModel::toggleFavorite) },
                emojiOverride = fit.emoji
            )
            FitKind.MEAL -> FoodRow(
                name = fit.name, line = fit.line, onOpen = null,
                onAdd = { viewModel.addTemplateToCart(fit.id) }, emojiOverride = fit.emoji
            )
            FitKind.RECIPE -> FoodRow(
                name = fit.name, line = fit.line,
                onOpen = { onOpenFood("recipe", fit.id) },
                onAdd = { onOpenFood("recipe", fit.id) },
                emojiOverride = fit.emoji, addLabel = "Log ${fit.name}"
            )
        }
    }
}
