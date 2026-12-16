package com.dirac.mactrack.data.ai

import org.junit.Assert.*
import org.junit.Test

class PhotoEstimateInputTest {
    @Test fun blankWeightKeepsDescriptionOrPhotoDefault() {
        assertEquals("What is this?", PhotoEstimateInput.prompt("  What is this? ", " "))
        assertEquals("Estimate the calories and macros of this food.", PhotoEstimateInput.prompt("", ""))
    }
    @Test fun weighedPhotoIncludesAmountAndUncertaintyWithUserQuestion() {
        val prompt = PhotoEstimateInput.prompt("Estimate this lunch.", "150.50")
        assertTrue(prompt.startsWith("Estimate this lunch."))
        assertTrue(prompt.contains("150.5 g"))
        assertTrue(prompt.contains("excluding the container"))
        assertTrue(prompt.contains("uncertainty"))
    }
    @Test fun decimalCommaIsAcceptedAndCanonicalised() {
        assertEquals(125.5, PhotoEstimateInput.grams(" 125,5 ")!!, 0.0)
        assertTrue(PhotoEstimateInput.prompt("", "125,5").contains("125.5 g"))
    }
    @Test fun invalidOrNonFiniteWeightIsRejected() {
        for (text in listOf("0", "-1", "NaN", "Infinity", "1e309", "abc", "1,2,3")) {
            assertFalse(text, PhotoEstimateInput.validWeight(text))
            try { PhotoEstimateInput.prompt("", text); fail(text) }
            catch (expected: IllegalArgumentException) { }
        }
    }
}
