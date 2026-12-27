package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistOrderTest {
    private fun video(id: String, title: String, channel: String, seconds: Long) =
        VideoItem("https://www.youtube.com/watch?v=$id", id, title, channel, durationSec = seconds)
    private val list = listOf(
        video("a", "otters", "Rivers", 300), video("b", "Zebras", "Plains", 60),
        video("c", "Élan", "Rivers", -1), video("d", "Bees", "Plains", 900),
    )
    private fun sorted(by: PlaylistSort) = by.apply(list).joinToString("") { it.id }

    @Test fun everyOrder() {
        assertEquals("capitals and accents don't matter", "dcab", sorted(PlaylistSort.TITLE))
        assertEquals("a channel's videos keep their order", "bdac", sorted(PlaylistSort.CHANNEL))
        assertEquals("no length goes last", "badc", sorted(PlaylistSort.SHORTEST))
        assertEquals("dabc", sorted(PlaylistSort.LONGEST))
        assertEquals("dcba", sorted(PlaylistSort.REVERSED))
    }

    @Test fun aVideoLeftPartwayIsNotWatched() {
        val positions = listOf(WatchPosition(list[0], 60_000, 300_000, 1), WatchPosition(list[1], 59_000, 60_000, 1))
        assertEquals(setOf("b", "d"), watchedIds(listOf(list[0], list[1], list[3]), positions))
    }
}
