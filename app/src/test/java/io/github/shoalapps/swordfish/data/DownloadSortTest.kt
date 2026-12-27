package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadSortTest {
    private fun saved(id: String, title: String) = OfflineVideo(VideoItem("https://www.youtube.com/watch?v=$id", id, title, "Channel"))
    private val list = listOf(saved("a", "Otters"), saved("b", "bees"), saved("c", "Whales"))
    private fun sorted(by: DownloadSort) = by.apply(list, mapOf("a" to 900L, "b" to 100L)).joinToString("") { it.video.id }

    @Test fun everyOrder() {
        assertEquals("cba", sorted(DownloadSort.NEWEST))
        assertEquals("one still downloading goes last", "abc", sorted(DownloadSort.LARGEST))
        assertEquals("bac", sorted(DownloadSort.TITLE))
    }
}
