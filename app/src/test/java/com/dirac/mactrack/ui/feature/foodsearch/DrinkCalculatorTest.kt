package com.dirac.mactrack.ui.feature.foodsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DrinkCalculatorTest {
    @Test
    fun caloriesComeFromAlcoholAndCarbs() {
        val beer = readDrink("355", "5", "")!!
        assertEquals(14.005, beer.alcoholG, 0.001)
        assertEquals(98.03, beer.kcal, 0.01)
        assertEquals(0.0, beer.carbG, 0.0)

        val withCarbs = readDrink("355", "5", "13")!!
        assertEquals(13.0, withCarbs.carbG, 0.0)
        assertEquals(98.03 + 52.0, withCarbs.kcal, 0.01)
    }

    @Test
    fun decimalCommasAreAccepted() {
        assertEquals(readDrink("44.5", "12.5", "2.5"), readDrink("44,5", "12,5", "2,5"))
        assertEquals(readDrink("150", "12.5", ""), readDrink("150", "12,500", ""))
    }

    @Test
    fun volumeMustBeAboveZero() {
        listOf("", "0", "-5", "abc").forEach { assertNull(it, readDrink(it, "5", "")) }
        assertNotNull(volumeRangeError("0"))
        assertNull(volumeRangeError("0.1"))
        assertNull(volumeRangeError(""))
    }

    @Test
    fun strengthMustBeAboveZeroAndAtMostOneHundred() {
        listOf("", "0", "100.1", "-5", "abc").forEach { assertNull(it, readDrink("355", it, "")) }
        assertNotNull(readDrink("355", "100", ""))
        assertNotNull(strengthRangeError("0"))
        assertNotNull(strengthRangeError("100,1"))
        assertNull(strengthRangeError("100"))
        assertNull(strengthRangeError(""))
    }

    @Test
    fun unreadableCarbsBlockLogging() {
        listOf("-1", "abc").forEach { assertNull(it, readDrink("355", "5", it)) }
        assertNotNull(readDrink("355", "5", "0"))
    }
}
