package com.dirac.mactrack.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberInputTest {
    private fun reads(expected: Double, vararg texts: String) =
        texts.forEach { assertEquals(it, expected, parseNumber(it) ?: Double.NaN, 0.0) }

    @Test
    fun thousandsSeparatorsAreAccepted() {
        reads(2200.0, "2200", "2,200", "2 200", "2\u00A0200", " 2,200 ", "2,200.")
        reads(1234567.0, "1,234,567")
        reads(1234.5, "1,234.5", "1.234,5", "1 234.5")
    }

    @Test
    fun decimalCommasAreAccepted() {
        reads(12.5, "12.5", "12,5")
        reads(0.125, "0,125", ".125", ",125")
        reads(12.0, "12,", "12.")
        reads(2.2, "2.200")
    }

    @Test
    fun aWeightNeverHasThousands() {
        assertEquals(64.5, parseNumber("64,500", grouping = false)!!, 0.0)
        assertEquals(64.5, parseNumber("64,5", grouping = false)!!, 0.0)
        assertNull(parseNumber("1,234.5", grouping = false))
    }

    @Test
    fun valuesTheAppFormatsItselfReadBack() {
        listOf(0.0005, 0.1, 100.0, 1.0E8).forEach { assertEquals(it, parseNumber(it.toString())!!, 0.0) }
    }

    @Test
    fun anythingElseIsRejected() {
        listOf("-300", "12 cookies", "abc", "1,2,3", "1.2.3", "12 5", "2,2000,1", "NaN", "Infinity", "5d", "0x1p3", ".", ",", "1E999")
            .forEach {
                assertNull(it, parseNumber(it))
                assertTrue(it, isBadNumber(it))
            }
    }

    @Test
    fun blankIsNotAnError() {
        assertNull(parseNumber(" "))
        assertFalse(isBadNumber(" "))
    }
}
