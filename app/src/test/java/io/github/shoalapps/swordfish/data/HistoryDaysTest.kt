package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class HistoryDaysTest {
    private val zone = ZoneOffset.UTC
    /** Half past midnight, when the last hour reaches into yesterday. */
    private val now = ZonedDateTime.of(2026, 12, 27, 0, 30, 0, 0, zone).toInstant().toEpochMilli()
    private val minute = 60_000L
    private fun video(id: String) = VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = id, channelName = "Test")

    @Test fun videosGoUnderTheDayTheyWereWatched() {
        val times = mapOf("a" to now - 5 * minute, "b" to now - 45 * minute, "c" to now - 3 * 1440 * minute)
        assertEquals(
            listOf(FeedDay.TODAY to listOf("a"), FeedDay.YESTERDAY to listOf("b"), FeedDay.WEEK to listOf("c"), FeedDay.EARLIER to listOf("old")),
            listOf("a", "b", "c", "old").map(::video).byDayWatched(times, now, zone).map { (day, v) -> day to v.map { it.id } },
        )
    }

    @Test fun noHeadingsWithoutAnyTimes() {
        assertEquals(listOf(null to listOf(video("a"), video("b"))), listOf(video("a"), video("b")).byDayWatched(emptyMap(), now, zone))
        assertTrue(emptyList<VideoItem>().byDayWatched(emptyMap(), now, zone).isEmpty())
    }

    @Test fun clearingKeepsWhatIsOlder() {
        assertTrue(HistoryRange.HOUR.covers(now - 45 * minute, now, zone))
        assertFalse(HistoryRange.HOUR.covers(now - 61 * minute, now, zone))
        assertTrue(HistoryRange.TODAY.covers(now - 5 * minute, now, zone))
        assertFalse(HistoryRange.TODAY.covers(now - 45 * minute, now, zone))
        assertFalse(HistoryRange.TODAY.covers(null, now, zone))
        assertTrue(HistoryRange.ALL.covers(null, now, zone))
    }

    @Test fun aBackupKeepsTheTimes() {
        val v = video("aaaaaaaaaaa")
        val read = Backup.decode(Backup(history = listOf(v), historyTimes = mapOf(v.id to 5L, "bad id" to 7L)).encode().decodeToString())
        assertEquals(mapOf(v.id to 5L), read.historyTimes)
        assertEquals("the phone's own time wins", 9L, read.addedTo(Backup(historyTimes = mapOf(v.id to 9L))) { "x" }.historyTimes[v.id])
    }
}
