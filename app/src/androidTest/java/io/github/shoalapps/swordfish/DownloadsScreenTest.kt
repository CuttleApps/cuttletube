package io.github.shoalapps.swordfish

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.ui.screens.DownloadsScreen
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The page of every download: its order, and clearing several at once. */
@RunWith(AndroidJUnit4::class)
class DownloadsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val offline get() = AppGraph.offline
    private fun video(id: String, title: String) = VideoItem("https://www.youtube.com/watch?v=$id", id, title, "Otters")

    @Before @After fun clear() = offline.videos.value.forEach { offline.remove(it.video.id) }

    private fun top(title: String) = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.top
    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun downloadsCanBeSortedAndRemovedTogether() {
        offline.keep(video("aaaaaaaaaaa", "Anemones"))
        offline.keep(video("bbbbbbbbbbb", "Barnacles"))
        compose.setContent { MaterialTheme { DownloadsScreen({}, {}) } }
        waitForText("Anemones")
        assertTrue("newest first", top("Barnacles") < top("Anemones"))
        compose.onNodeWithText("Title").performClick()
        compose.waitUntil(10_000) { top("Anemones") < top("Barnacles") }

        compose.onNodeWithText("Anemones").performTouchInput { longClick() }
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("Select all").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Select all").performClick()
        compose.onNodeWithContentDescription("Remove").performClick()
        compose.waitUntil(10_000) { offline.videos.value.isEmpty() }
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription("Select all").fetchSemanticsNodes().isEmpty() }
    }
}
