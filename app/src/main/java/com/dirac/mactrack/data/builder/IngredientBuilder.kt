package com.dirac.mactrack.data.builder

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

// One draft ingredient collected while building a meal or recipe: a saved-food id (food_items),
// its display name, and how many servings of it the meal/recipe uses.
data class DraftIngredient(
    val foodId: String,
    val name: String,
    val servings: Double = 1.0
)

// The in-memory draft ingredient list shared between a Create screen (Create Meal / Create Recipe)
// and the food-search screen reused as an ingredient picker. When you tap "+" on a Create screen it
// navigates to the search screen in "picker" mode, which appends here; the Create screen reads the
// same list, so picks survive the navigation round-trip. Only Android task state backs this draft.
class IngredientBuilderRepository {
    private val _items = MutableStateFlow<List<DraftIngredient>>(emptyList())
    val items: StateFlow<List<DraftIngredient>> = _items.asStateFlow()
    private var owner: String? = null
    private var loaded = false

    // A fresh navigation entry gets a new id, even when reopening the same saved recipe.
    // Return true if we still need to load the original ingredients from Room.
    internal fun open(state: SavedStateHandle, editing: Boolean): Boolean {
        val id = state.get<String>("draftId") ?: UUID.randomUUID().toString().also { state["draftId"] = it }
        if (id != owner) {
            clear()
            owner = id
            loaded = !editing
        }
        return !loaded
    }

    internal fun saveTask(): Bundle? {
        val id = owner ?: return null
        val rows = items.value
        // Bound the contribution to the shared activity transaction, including string padding.
        if (rows.sumOf { 40L + 2L * (it.foodId.length + it.name.length) } > 128 * 1024) return null
        return Bundle().apply {
            putString("id", id)
            putBoolean("loaded", loaded)
            putStringArrayList("foods", rows.mapTo(ArrayList()) { it.foodId })
            putStringArrayList("names", rows.mapTo(ArrayList()) { it.name })
            putDoubleArray("servings", DoubleArray(rows.size) { rows[it].servings })
        }
    }

    internal fun startTask(saved: Bundle?) {
        clear()
        val id = saved?.getString("id") ?: return
        val foods = saved.getStringArrayList("foods") ?: return
        val names = saved.getStringArrayList("names") ?: return
        val servings = saved.getDoubleArray("servings") ?: return
        if (foods.size != names.size || foods.size != servings.size) return
        owner = id
        loaded = saved.getBoolean("loaded")
        _items.value = foods.indices.map { DraftIngredient(foods[it], names[it], servings[it]) }
    }

    // Adding a food already in the draft bumps its servings by one, so tapping the same food twice
    // in the picker reads as "two servings" rather than a duplicate row.
    fun add(foodId: String, name: String) {
        val current = _items.value
        val index = current.indexOfFirst { it.foodId == foodId }
        _items.value = if (index >= 0) {
            current.mapIndexed { i, it -> if (i == index) it.copy(servings = it.servings + 1.0) else it }
        } else {
            current + DraftIngredient(foodId, name, 1.0)
        }
    }

    fun setServings(foodId: String, servings: Double) {
        _items.value = _items.value.map { if (it.foodId == foodId) it.copy(servings = servings) else it }
    }

    // Publish the initial list atomically so a task snapshot never saves a partial Room load.
    internal fun finishLoading(original: List<DraftIngredient>) {
        val rows = linkedMapOf<String, DraftIngredient>()
        for (pick in original + items.value) {
            val existing = rows[pick.foodId]
            rows[pick.foodId] = pick.copy(servings = pick.servings + (existing?.servings ?: 0.0))
        }
        _items.value = rows.values.toList()
        loaded = true
    }

    // Replacing with a food already in the draft combines both serving counts.
    fun replace(missingId: String, replacementId: String, name: String) {
        val rows = items.value
        val missing = rows.firstOrNull { it.foodId == missingId } ?: return
        val existing = rows.firstOrNull { it.foodId == replacementId }
        _items.value = if (existing == null) {
            rows.map { if (it == missing) DraftIngredient(replacementId, name, it.servings) else it }
        } else {
            rows.filterNot { it.foodId == missingId }.map {
                if (it == existing) it.copy(servings = it.servings + missing.servings) else it
            }
        }
    }

    fun remove(foodId: String) {
        _items.value = _items.value.filterNot { it.foodId == foodId }
    }

    fun clear() {
        owner = null
        loaded = false
        _items.value = emptyList()
    }
}
