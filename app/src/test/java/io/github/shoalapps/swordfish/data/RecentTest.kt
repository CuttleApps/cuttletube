package io.github.shoalapps.swordfish.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentTest {
    private var now = 0L
    private val recent = Recent<String>(2, 1_000) { now }

    @Test fun anAnswerIsKeptForAWhile() = runBlocking {
        var asked = 0
        repeat(3) { assertEquals("reef", recent.orElse("a") { asked++; "reef" }) }
        assertEquals(1, asked)
        now = 1_001
        recent.orElse("a") { asked++; "reef" }
        assertEquals(2, asked)
    }

    @Test fun aFailureIsNotKept() = runBlocking {
        assertTrue(runCatching { recent.orElse("a") { error("no signal") } }.isFailure)
        assertEquals("reef", recent.orElse("a") { "reef" })
    }

    @Test fun theOneUsedLongestAgoGoesFirst() {
        recent["a"] = "1"; recent["b"] = "2"
        recent["a"]
        recent["c"] = "3"
        assertEquals(listOf("1", null, "3"), listOf("a", "b", "c").map { recent[it] })
    }

    @Test fun savedSubscriptionsLeaveOutPeopleYouStoppedFollowing() {
        fun by(channel: String) = VideoItem(url = "https://www.youtube.com/watch?v=$channel", id = channel, title = channel, channelName = channel, channelUrl = channel)
        val saved = listOf(by("a"), by("b"))
        assertEquals(listOf("b"), SubsCache.stillFollowed(saved, listOf(Sub("b", "b", null)), signedIn = false).map { it.id })
        assertEquals(saved, SubsCache.stillFollowed(saved, emptyList(), signedIn = true))
    }
}
