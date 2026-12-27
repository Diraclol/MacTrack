package com.dirac.mactrack.ui.feature.foodsearch

import com.dirac.mactrack.data.off.OffProduct
import org.junit.Assert.assertEquals
import org.junit.Test

class BrandedLineTest {
    private val bar = OffProduct("123", "Bar", 400.0, 10.0, 60.0, 12.0, "serving (45 g)", 1.0, 45.0, true)
    private val water = OffProduct("456", "Water", 0.0, 0.0, 0.0, 0.0)

    @Test
    fun missingCaloriesAreNotShownAsZero() {
        val unlisted = bar.copy(kcalPer100 = 0.0, hasCalories = false)
        assertEquals("No calories listed · 5P 27C 5F · per serving (45 g)", brandedLine(unlisted, null))
        assertEquals("No calories listed · 10P 60C 12F · per 100 g", brandedLine(unlisted, emptyMap()))
    }

    @Test
    fun listedCaloriesIncludingZeroAreShown() {
        assertEquals("180 cal · 5P 27C 5F · per serving (45 g)", brandedLine(bar, null))
        assertEquals("0 cal · 0P 0C 0F · per 100 g (weight fallback)", brandedLine(water, null))
    }
}
