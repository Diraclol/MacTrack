package com.dirac.mactrack.data.dao

import com.dirac.mactrack.data.entity.MealEntry

// What one food log action did, as the exact rows before and after it. A delete has no rows after,
// a paste has none before, and a move has both. A recurring meal that was logged or skipped is in
// handled, so undo can suggest it again.
class FoodLogChange(
    val before: List<MealEntry>,
    val after: List<MealEntry>,
    val handled: HandledRecurring? = null
) {
    val size: Int get() = maxOf(before.size, after.size)
}

// A repeat rule that was dealt with on one ISO day.
data class HandledRecurring(val ruleId: String, val date: String)

internal data class UndoPlan(val restore: List<MealEntry>, val remove: List<MealEntry>, val kept: Int)

// Undo only touches a row that is still exactly as the action left it. A row the user has changed
// since is kept as it is and counted, so undoing never throws away newer work.
internal fun undoPlan(change: FoodLogChange, current: List<MealEntry>): UndoPlan {
    val before = change.before.associateBy { it.id }
    val after = change.after.associateBy { it.id }
    val now = current.associateBy { it.id }
    val restore = mutableListOf<MealEntry>()
    val remove = mutableListOf<MealEntry>()
    var kept = 0
    (before.keys + after.keys).forEach { id ->
        val original = before[id]
        val row = now[id]
        when {
            row == original -> Unit // Already back to how it was.
            row != after[id] -> kept++
            original != null -> restore += original
            row != null -> remove += row
        }
    }
    return UndoPlan(restore, remove, kept)
}
