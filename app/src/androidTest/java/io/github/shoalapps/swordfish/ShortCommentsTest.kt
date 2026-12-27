package io.github.shoalapps.swordfish

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.Comment
import io.github.shoalapps.swordfish.data.Paged
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.player.CommentThread
import io.github.shoalapps.swordfish.ui.screens.ShortComments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.schabi.newpipe.extractor.Page

/** Comments on a Short carry on past the first page, and so do their replies. */
@RunWith(AndroidJUnit4::class)
class ShortCommentsTest {
    @get:Rule val compose = createComposeRule()
    private val short = VideoItem(url = "https://www.youtube.com/shorts/aaaaaaaaaaa", id = "aaaaaaaaaaa", title = "A Short", channelName = "Test")
    private var closed = false
    private var repliesWork = true

    private fun comment(id: String, replies: Int = 0) = Comment(
        id = id, repliesPage = if (replies > 0) Page("replies-1") else null, author = "@$id", avatar = null,
        html = "Words of $id", likes = 0, date = null, replies = replies, pinned = false, hearted = false,
    )

    private fun open() = compose.setContent {
        MaterialTheme {
            ShortComments(short, onLink = {}, onDismiss = { closed = true }) { scope ->
                CommentThread(
                    scope,
                    fetch = { _, page ->
                        if (page == null) Paged(listOf(comment("first", replies = 3)) + List(19) { comment("a$it") }, Page("more"), 25)
                        else Paged(List(5) { comment("b$it") }, null)
                    },
                    fetchReplies = { _, page ->
                        if (!repliesWork) error("no answer")
                        if (page.url == "replies-1") Paged(listOf(comment("r1"), comment("r2")), Page("replies-2")) else Paged(listOf(comment("r3")), null)
                    },
                )
            }
        }
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    @Test fun commentsCarryOnPastTheFirstPage() {
        open()
        waitFor("Words of first")
        compose.onNodeWithTag("comments").performScrollToNode(hasText("Words of a18"))
        compose.waitForIdle()
        compose.onNodeWithTag("comments").performScrollToNode(hasText("Words of b4"))
        compose.onNodeWithContentDescription("Close comments").performClick()
        compose.waitForIdle()
        assertTrue(closed)
    }

    @Test fun repliesOpenCarryOnAndClose() {
        open()
        waitFor("3 replies")
        repliesWork = false
        compose.onNodeWithText("3 replies").performClick()
        waitFor("Couldn't load replies. Try again.")
        repliesWork = true
        compose.onNodeWithText("Couldn't load replies. Try again.").performClick()
        waitFor("Words of r2")
        compose.onNodeWithText("Show more replies").performClick()
        waitFor("Words of r3")
        assertEquals("nothing twice", 1, shown("Words of r1"))
        assertEquals("that was the last page", 0, shown("Show more replies"))
        compose.onNodeWithText("Hide replies").performClick()
        compose.waitForIdle()
        assertEquals(0, shown("Words of r1"))
    }
}
