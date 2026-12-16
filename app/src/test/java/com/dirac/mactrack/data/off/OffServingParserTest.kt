package com.dirac.mactrack.data.off

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OffServingParserTest {

    @Test
    fun parsesDeclaredServingQuantityAndSize() {
        val serving = OffServingParser.parse(
            servingQuantity = 30.0,
            servingQuantityUnit = "g",
            servingSize = "2 cookies (30 g)"
        )
        assertTrue(serving.hasDeclaredServing)
        assertEquals(30.0, serving.grams, 0.01)
        assertEquals(1.0, serving.defaultAmount, 0.01)
        assertEquals("serving (2 cookies (30 g))", serving.unitLabel)
    }

    @Test
    fun parsesWeightFromServingSizeWhenQuantityMissing() {
        val serving = OffServingParser.parse(
            servingQuantity = Double.NaN,
            servingQuantityUnit = "",
            servingSize = "1 cup (240 ml)"
        )
        assertTrue(serving.hasDeclaredServing)
        assertEquals(240.0, serving.grams, 0.01)
        assertEquals("serving (1 cup (240 ml))", serving.unitLabel)
    }

    @Test
    fun convertsOuncesToGrams() {
        val serving = OffServingParser.parse(
            servingQuantity = 2.0,
            servingQuantityUnit = "oz",
            servingSize = ""
        )
        assertTrue(serving.hasDeclaredServing)
        assertEquals(56.699, serving.grams, 0.01)
    }

    @Test
    fun fallsBackTo100gWhenServingQuantityConflictsWithServingSize() {
        val serving = OffServingParser.parse(
            servingQuantity = 300.0,
            servingQuantityUnit = "g",
            servingSize = "2 cookies (30 g)"
        )
        assertFalse(serving.hasDeclaredServing)
        assertEquals("g", serving.unitLabel)
        assertEquals(100.0, serving.defaultAmount, 0.01)
    }

    @Test
    fun fallsBackTo100gWhenMissingOrInvalidUnit() {
        val missing = OffServingParser.parse(Double.NaN, "", "")
        assertFalse(missing.hasDeclaredServing)
        assertEquals("g", missing.unitLabel)
        assertEquals(100.0, missing.defaultAmount, 0.01)

        val badUnit = OffServingParser.parse(15.0, "%", "15%")
        assertFalse(badUnit.hasDeclaredServing)
        assertEquals("g", badUnit.unitLabel)
        assertEquals(100.0, badUnit.defaultAmount, 0.01)
    }
}
