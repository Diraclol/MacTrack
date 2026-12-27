package com.dirac.mactrack.ui.feature.foodsearch

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.food.LabelNote
import com.dirac.mactrack.ui.theme.MacTrackTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabelNoteCardTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun eachNoteHasItsOwnMessage() {
        compose.setContent { MacTrackTheme { Column { LabelNote.entries.forEach { LabelNoteCard(it) } } } }
        compose.onNodeWithText("Check the label").assertIsDisplayed()
        compose.onNodeWithText("No calories listed").assertIsDisplayed()
    }
}
