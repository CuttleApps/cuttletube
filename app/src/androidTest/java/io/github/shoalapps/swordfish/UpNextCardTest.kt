package io.github.shoalapps.swordfish

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.ui.player.UpNextCard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The card shown before the next video starts by itself. */
@RunWith(AndroidJUnit4::class)
class UpNextCardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun itFitsOverASmallVideoAndCanBeAnswered() {
        val video = VideoItem("https://www.youtube.com/watch?v=aaaaaaaaaaa", "aaaaaaaaaaa", "A long title about otters that needs more than one line on most phones", "Otters")
        var seconds by mutableIntStateOf(5)
        var played = 0
        var cancelled = 0
        compose.setContent {
            MaterialTheme { Box(Modifier.fillMaxWidth().height(200.dp)) { UpNextCard(video, seconds, { played++ }, { cancelled++ }) } }
        }
        compose.onNodeWithText("Up next in 5").assertIsDisplayed()
        compose.runOnIdle { seconds = 4 }
        compose.onNodeWithText("Up next in 4").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed().performClick()
        compose.onNodeWithText("Play now").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("1 1", "$cancelled $played") }
    }
}
