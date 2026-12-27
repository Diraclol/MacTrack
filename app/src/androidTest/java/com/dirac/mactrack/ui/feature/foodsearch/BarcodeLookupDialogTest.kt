package com.dirac.mactrack.ui.feature.foodsearch

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.ui.theme.MacTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BarcodeLookupDialogTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val taps = mutableListOf<String>()

    private fun show(lookupFailed: Boolean) = compose.setContent {
        MacTrackTheme {
            BarcodeLookupDialog(
                barcode = "3017620422003", lookupFailed = lookupFailed,
                onRetry = { taps += "retry" }, onCreateFood = { taps += "create" },
                onScanAgain = { taps += "scan" }, onDismiss = {}
            )
        }
    }

    @Test
    fun aFailedRequestOffersRetryAndManualEntry() {
        show(lookupFailed = true)
        compose.onNodeWithText("Couldn't reach Open Food Facts").assertIsDisplayed()
        compose.onNodeWithText("Barcode not recognized").assertDoesNotExist()
        compose.onNodeWithText("3017620422003").assertIsDisplayed()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText("Create food").performClick()
        assertEquals(listOf("retry", "create"), taps)
    }

    @Test
    fun anUnknownBarcodeKeepsItsActionsAndCopiesTheDigits() {
        show(lookupFailed = false)
        compose.onNodeWithText("Barcode not recognized").assertIsDisplayed()
        compose.onNodeWithText("Try again").assertDoesNotExist()
        compose.onNodeWithContentDescription("Copy barcode").performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            assertEquals("3017620422003", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
        compose.onNodeWithText("Scan again").performClick()
        compose.onNodeWithText("Create food").performClick()
        assertEquals(listOf("scan", "create"), taps)
    }
}
