package com.dirac.mactrack.data.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.util.UUID

// A repeat rule for a saved meal: suggest it in the food log at this hour on these weekdays.
// It is only ever a suggestion, so nothing here counts as food until the user logs it.
// No foreign key: saving a meal replaces its row, and a cascade would then delete its rules.
@Entity(tableName = "recurring_meals")
data class RecurringMeal(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val templateId: String,           // which MealTemplate this belongs to
    val hour: Int,                    // 0..23
    val weekdays: Int,                // one bit per day, Monday = 1 up to Sunday = 64
    val handledDate: String? = null   // ISO day it was last logged or skipped, so it hides for that day
) {
    fun repeatsOn(day: DayOfWeek): Boolean = weekdays and weekdayBit(day) != 0
}

// Every weekday bit set.
const val EVERY_DAY = 127

fun weekdayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

// A rule with the name of its meal.
data class NamedRecurringMeal(@Embedded val rule: RecurringMeal, val mealName: String)
