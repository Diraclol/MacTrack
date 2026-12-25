package com.dirac.mactrack.data.food

import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.repository.FoodRepository

// Reopen a logged entry as a FoodDetail: the current food only supplies the portion list, while the
// nutrition always comes from the entry, so editing a food never changes what was already logged.
// Without the food (or its logged unit) the entry's own unit is the only choice. Shared by the food detail screen (entry mode) and the food-log edit
// sheet so both offer the same units. Runs blocking work; call on Dispatchers.IO.
suspend fun entryFoodDetail(entry: MealEntry, cnf: CnfRepository, foods: FoodRepository): FoodDetail {
    val logged = entry.unitLabel
    val real = when (entry.sourceType) {
        "cnf" -> entry.sourceId?.toIntOrNull()?.let { code ->
            cnf.getFood(code)?.let { f -> cnfFoodDetail(f, cnf.measures(f.code)) }
        }
        "custom" -> entry.sourceId?.let { fid -> foods.getFood(fid)?.let { foodItemDetail(it) } }
        else -> null
    }
    return if (real != null && logged != null && real.units.any { it.label == logged }) {
        real.withLoggedNutrition(entry, logged)
    } else {
        mealEntryDetail(entry)
    }
}

// Keeps this food's portions but fills them with the nutrition frozen in the entry. The logged unit
// scales directly. Other units go through the grams saved with the entry, not the food's current
// serving size, which may have changed since; units that can't be converted that way are left out.
internal fun FoodDetail.withLoggedNutrition(entry: MealEntry, loggedLabel: String): FoodDetail {
    val snapshot = mealEntryDetail(entry)
    val loggedPer = snapshot.units.single().per
    val loggedGrams = (entry.quantity / snapshot.defaultAmount).takeIf { entry.unit == "g" && it > 0.0 }
    return FoodDetail(
        name = entry.foodName,
        units = units.mapNotNull { unit ->
            val grams = unit.grams
            when {
                unit.label == loggedLabel -> unit.copy(per = loggedPer, grams = loggedGrams)
                loggedGrams == null || grams == null -> null
                else -> unit.copy(per = loggedPer * (grams / loggedGrams))
            }
        },
        defaultUnitLabel = loggedLabel,
        defaultAmount = snapshot.defaultAmount
    )
}
