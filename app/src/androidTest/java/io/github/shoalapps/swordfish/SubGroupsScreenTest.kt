package io.github.shoalapps.swordfish

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.channelKey
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Making, opening, and deleting a group on the Subscriptions page. */
class SubGroupsScreenTest : TubeTest() {
    private val otters = Sub("https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa", "Otter Channel")
    private val bread = Sub("https://www.youtube.com/channel/UCbbbbbbbbbbbbbbbbbbbbbb", "Bread Channel")

    @Before fun subscribe() {
        clear()
        compose.runOnUiThread { AppGraph.store.mergeSubs(listOf(otters, bread)) }
    }

    @After fun clear() {
        compose.runOnUiThread {
            AppGraph.store.subGroups.value.forEach { AppGraph.store.deleteSubGroup(it.id) }
            AppGraph.store.replaceSubs(emptyList())
        }
    }

    private fun isChip(name: String) = hasText(name) and hasAnyAncestor(hasTestTag("subGroups"))
    private fun chip(name: String) = compose.onNode(isChip(name))

    /** Waits for something to stay in one place for half a second of real time, which is what the keyboard moves in. */
    private fun waitUntilStill(node: SemanticsNodeInteraction) {
        var last = node.fetchSemanticsNode().boundsInWindow
        var since = System.currentTimeMillis()
        compose.waitUntil(10_000) {
            val now = node.fetchSemanticsNode().boundsInWindow
            if (now != last) { last = now; since = System.currentTimeMillis() }
            System.currentTimeMillis() - since > 500
        }
    }

    @Test fun aGroupCanBeMadeOpenedAndDeleted() {
        tab("Subscriptions").performClick()
        waitForText("New group")
        chip("New group").performClick()
        waitFor(hasTestTag("groupName"))
        val otterRow = compose.onNode(isToggleable() and hasText("Otter Channel"))
        waitUntilStill(otterRow)
        otterRow.performClick()
        otterRow.assertIsOn()
        compose.onNodeWithTag("groupName").performTextInput("Animals")
        // The keyboard pushes the sheet up as it opens, and a tap aimed before that misses.
        val save = compose.onNodeWithText("Save")
        waitUntilStill(save)
        save.assertIsEnabled().performClick()
        compose.waitUntil(10_000) { AppGraph.store.subGroups.value.isNotEmpty() }

        // The new group opens, with only its own channel in the row of pictures.
        // The name box says "Animals" too, until its sheet has gone.
        waitFor(isChip("Animals"))
        chip("Animals").assertIsSelected()
        waitForGone("Bread Channel")
        assertTrue(!gone(hasText("Otter Channel")))
        assertEquals(setOf(channelKey(otters.url)), AppGraph.store.subGroups.value.single().channels)

        chip("All").performClick()
        waitForText("Bread Channel")

        chip("Animals").performClick()
        waitForText("Edit group")
        chip("Edit group").performClick()
        waitForText("Delete")
        compose.onNodeWithText("Delete").performClick()
        waitForText("Delete this group?")
        // The sheet behind the question has a Delete button too.
        compose.onNode(hasText("Delete") and hasAnyAncestor(hasAnyDescendant(hasText("Delete this group?")))).performClick()
        waitForGone("Animals")
        waitForText("Bread Channel")
        assertTrue(AppGraph.store.subGroups.value.isEmpty())
    }

    @Test fun aFilterStaysInViewUntilYouClearIt() {
        tab("Subscriptions").performClick()
        waitForDescription("Filter videos")
        compose.onNodeWithContentDescription("Filter videos").performClick()
        waitForText("Not watched")
        compose.onNodeWithText("Not watched").performClick()
        waitFor(hasTestTag("subsFilter"))
        compose.onNodeWithTag("subsFilter").performClick()
        compose.waitUntil(10_000) { gone(hasTestTag("subsFilter")) }
    }

    private fun waitForGone(text: String) = compose.waitUntil(10_000) { gone(hasText(text)) }

    @Test fun aChannelYouLeaveCanBeFollowedAgain() {
        tab("Subscriptions").performClick()
        waitForDescription("All subscriptions")
        compose.onNodeWithContentDescription("All subscriptions").performClick()
        waitForText("Search channels")
        waitForText("Bread Channel")
        val search = compose.onNode(hasSetTextAction())
        search.performTextInput("otter")
        waitForGone("Bread Channel")
        waitUntilStill(compose.onNodeWithText("Otter Channel"))

        compose.onNodeWithText("Subscribed").performClick()
        compose.waitUntil(10_000) { AppGraph.store.subs.value.map { it.url } == listOf(bread.url) }
        waitForText("Subscribe")
        compose.onNodeWithText("Subscribe").performClick()
        compose.waitUntil(10_000) { AppGraph.store.isSubscribed(otters.url) }
    }
}
