package com.dirac.mactrack.data.cart

import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import com.dirac.mactrack.data.food.loggedNutrients
import com.dirac.mactrack.data.food.stagePortion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.UUID

data class CartItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val quantity: Double,
    val amount: Double,
    val unit: String,
    val nutrients: Nutrients,
    val sourceType: String = "unknown",
    val sourceId: String? = null,
    val unitLabel: String,
    val units: List<PortionUnit>
) {
    fun withPortion(amount: Double, unit: PortionUnit, keepExactQuantity: Boolean = false): CartItem {
        if (!keepExactQuantity && amount == this.amount && unit.label == unitLabel) return this
        val portion = stagePortion(amount, unit, keepExactQuantity)
        return copy(
            amount = amount,
            quantity = portion.quantity,
            unit = portion.unit,
            nutrients = portion.nutrients,
            unitLabel = unit.label,
            units = (units + unit).distinctBy { it.label }
        )
    }
}

fun FoodDetail.toCartItem(
    amount: Double,
    unit: PortionUnit,
    sourceType: String,
    sourceId: String?,
    keepExactQuantity: Boolean = false
): CartItem {
    val portion = stagePortion(amount, unit, keepExactQuantity)
    return CartItem(
        name = name, quantity = portion.quantity, amount = amount, unit = portion.unit,
        nutrients = portion.nutrients, sourceType = sourceType, sourceId = sourceId,
        unitLabel = unit.label, units = (units + unit).distinctBy { it.label }
    )
}

// Repeat the exact logged portion even when the original food has changed or is offline.
fun MealEntry.toCartItem(): CartItem {
    val nutrients = loggedNutrients()
    val label = unitLabel ?: unit
    val portionAmount = amount.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
    val grams = quantity.takeIf { unit == "g" && it.isFinite() && it > 0.0 }
        ?.div(portionAmount)
    val perUnit = nutrients * (1.0 / portionAmount)
    val units = buildList {
        add(PortionUnit(label, perUnit, grams))
        if (grams != null && label != "g") {
            add(PortionUnit("g", perUnit * (1.0 / grams), 1.0))
        }
    }
    return CartItem(
        name = foodName, quantity = quantity, amount = amount, unit = unit, nutrients = nutrients,
        sourceType = sourceType, sourceId = sourceId, unitLabel = label, units = units
    )
}

// The queue belongs to the day the user was viewing when they staged a food.
class CartRepository {
    private val carts = mutableMapOf<LocalDate, DayCart>()

    @Synchronized
    fun forDay(date: LocalDate): DayCart = carts.getOrPut(date) { DayCart() }

    @Synchronized
    internal fun saveTask(): ByteArray? {
        val days = carts.mapValues { it.value.items.value }.filterValues { it.isNotEmpty() }
        return try {
            encodeCart(days)
        } catch (_: java.io.IOException) {
            null // A field too large to encode must not crash the activity on backgrounding.
        }
    }

    @Synchronized
    internal fun startTask(saved: ByteArray?) {
        // A new launcher task can reuse the old Application after a swipe from Recents.
        carts.clear()
        if (saved == null) return
        val days = runCatching { decodeCart(saved) }.getOrNull() ?: return
        for ((day, items) in days) forDay(day).addAll(items)
    }
}

class DayCart {
    private val _items = MutableStateFlow<List<CartItem>>(emptyList())
    val items: StateFlow<List<CartItem>> = _items.asStateFlow()

    fun add(item: CartItem) = addAll(listOf(item))
    fun addAll(items: List<CartItem>) { _items.update { it + items } }
    fun remove(id: String) { _items.update { items -> items.filterNot { it.id == id } } }
    fun updatePortion(id: String, amount: Double, unit: PortionUnit, keepExactQuantity: Boolean = false) {
        if (!amount.isFinite() || amount <= 0.0) return
        _items.update { items -> items.map { if (it.id == id) it.withPortion(amount, unit, keepExactQuantity) else it } }
    }
    fun clear() { _items.value = emptyList() }
}
