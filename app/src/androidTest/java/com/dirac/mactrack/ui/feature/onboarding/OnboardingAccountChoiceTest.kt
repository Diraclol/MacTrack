package com.dirac.mactrack.ui.feature.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dirac.mactrack.ui.theme.MacTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OnboardingAccountChoiceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun accountPlaceholderDoesNotAdvanceUntilLocalContinue() {
        var continued = 0
        compose.setContent {
            MacTrackTheme { OnboardingAccountChoice(onContinue = { continued++ }) }
        }
        compose.onNodeWithText("Create an account").performClick()
        compose.onNodeWithText("Accounts are coming soon").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, continued) }
        compose.onNode(hasText("Back") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Continue without an account").performClick()
        compose.runOnIdle { assertEquals(1, continued) }
    }

    @Test fun comingSoonDialogOffersLocalContinue() {
        var continued = 0
        compose.setContent {
            MacTrackTheme { OnboardingAccountChoice(onContinue = { continued++ }) }
        }
        compose.onNodeWithText("Create an account").performClick()
        compose.onNode(hasText("Continue without an account") and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(1, continued) }
    }
}
