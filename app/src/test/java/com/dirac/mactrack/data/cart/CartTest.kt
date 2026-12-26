package com.dirac.mactrack.data.cart

import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.food.FoodDetail
import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CartTest {
    @Test
    fun taskRestoreKeepsExactPortionsAndSeparateDaysUntilCleared() {
        val day = LocalDate.of(2026, 5, 1)
        val next = day.plusDays(1)
        val nutrients = Nutrients(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0)
        val cup = PortionUnit("cup", nutrients, 230.0)
        val scoop = PortionUnit("scoop", nutrients * 0.5, null)
        val food = FoodDetail("Café", listOf(cup, scoop), "cup", 1.0)
        val first = food.toCartItem(1.0 / 7, cup, "branded", "00123", keepExactQuantity = true)
        val second = food.toCartItem(2.0, scoop, "quick", null)
        val cart = CartRepository()
        cart.forDay(day).addAll(listOf(first, second))
        cart.forDay(next).add(second)

        val restored = CartRepository()
        restored.startTask(cart.saveTask())
        assertEquals(listOf(first, second), restored.forDay(day).items.value)
        assertEquals(listOf(second), restored.forDay(next).items.value)
        restored.forDay(day).clear()
        restored.startTask(restored.saveTask())
        assertEquals(emptyList<CartItem>(), restored.forDay(day).items.value)
        assertEquals(listOf(second), restored.forDay(next).items.value)

        restored.startTask(null)
        assertNull(restored.saveTask())
        assertEquals(emptyList<CartItem>(), restored.forDay(next).items.value)
    }

    @Test
    fun recentItemUsesLastPortionAndFrozenNutrition() {
        val entry = MealEntry(
            date = "2026-09-02", timeMinutes = 720, foodName = "Yogurt",
            amount = 1.5, quantity = 180.0, unit = "g", unitLabel = "cup",
            calories = 192.0, proteinG = 18.0, carbG = 18.0, fatG = 5.0,
            sodiumMg = 90.0, sourceType = "branded", sourceId = "1234"
        )

        val item = entry.toCartItem()

        assertNotEquals(entry.id, item.id)
        assertEquals(1.5, item.amount, 0.0)
        assertEquals("cup", item.unitLabel)
        assertEquals(180.0, item.quantity, 0.0)
        assertEquals(192.0, item.nutrients.kcal, 0.0)
        assertEquals("1234", item.sourceId)

        val smaller = item.withPortion(0.75, item.units.first())
        assertEquals(90.0, smaller.quantity, 0.0)
        assertEquals(96.0, smaller.nutrients.kcal, 0.0)
        assertEquals(45.0, smaller.nutrients.sodium, 0.0)
    }

    @Test
    fun legacyRecentUsesStoredUnitWhenDisplayLabelIsMissing() {
        val entry = MealEntry(
            date = "2026-09-02", timeMinutes = 720, foodName = "Soup",
            amount = 2.0, quantity = 2.0, unit = "bowl",
            calories = 300.0, proteinG = 18.0, carbG = 20.0, fatG = 10.0
        )

        val item = entry.toCartItem()
        assertEquals("bowl", item.unitLabel)
        assertEquals(listOf("bowl"), item.units.map { it.label })
        assertEquals(150.0, item.withPortion(1.0, item.units.single()).nutrients.kcal, 0.0)
    }

    @Test
    fun editingOneQueuedItemByGramsPreservesDuplicateAndProvenance() {
        val cart = CartRepository().forDay(LocalDate.of(2026, 5, 1))
        val serving = PortionUnit("serving", Nutrients.ZERO.copy(kcal = 160.0), 80.0)
        val gram = PortionUnit("g", Nutrients.ZERO.copy(kcal = 2.0), 1.0)
        val detail = FoodDetail("Rice", listOf(serving, gram), "serving", 1.0)
        val first = detail.toCartItem(1.0, serving, "custom", "rice")
        val second = detail.toCartItem(2.0, serving, "custom", "rice")
        cart.addAll(listOf(first, second))

        cart.updatePortion(first.id, 50.0, gram)
        val updated = cart.items.value.first()
        assertEquals(first.id, updated.id)
        assertEquals("rice", updated.sourceId)
        assertEquals("g", updated.unitLabel)
        assertEquals(100.0, updated.nutrients.kcal, 0.0)
        assertEquals(second, cart.items.value[1])

        cart.updatePortion(first.id, 0.0, gram)
        assertEquals(updated, cart.items.value.first())
        cart.remove(second.id)
        assertEquals(listOf(updated), cart.items.value)
    }
}
