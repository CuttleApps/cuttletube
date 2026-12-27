package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class SubsFeedTest {
    private val zone = ZoneOffset.UTC
    /** Ten in the morning. */
    private val now = ZonedDateTime.of(2026, 12, 27, 10, 0, 0, 0, zone).toEpochSecond()
    private fun video(id: String, hoursAgo: Long? = null, text: String? = null, live: Boolean = false) = VideoItem(
        url = "https://www.youtube.com/watch?v=$id", id = id, title = id, channelName = "Test",
        uploaded = text, uploadedEpoch = hoursAgo?.let { now - it * 3600 }, isLive = live,
    )
    private fun day(v: VideoItem) = v.feedDay(now, zone)

    @Test fun daysFollowTheCalendar() {
        assertEquals(FeedDay.TODAY, day(video("a", 9)))
        assertEquals("before midnight is yesterday", FeedDay.YESTERDAY, day(video("a", 11)))
        assertEquals(FeedDay.WEEK, day(video("a", 48)))
        assertEquals(FeedDay.MONTH, day(video("a", 24 * 7)))
        assertEquals(FeedDay.EARLIER, day(video("a", 24 * 60)))
        assertEquals("a clock that runs ahead", FeedDay.TODAY, day(video("a", -5)))
    }

    @Test fun youTubesOwnWordsWorkToo() {
        assertEquals(FeedDay.TODAY, day(video("a", text = "3 hours ago")))
        assertEquals(FeedDay.YESTERDAY, day(video("a", text = "Streamed 1 day ago")))
        assertEquals(FeedDay.MONTH, day(video("a", text = "2 weeks ago")))
        assertEquals(FeedDay.TODAY, day(video("a", live = true)))
        assertNull(day(video("a", text = "hace 3 horas")))
        assertNull(day(video("a")))
    }

    @Test fun theFeedKeepsItsOrderUnderEachHeading() {
        val feed = listOf(video("top"), video("a", 1), video("b", 30), video("lost"), video("c", 2), video("d", 24 * 90))
        assertEquals(
            listOf(null to listOf("top"), FeedDay.TODAY to listOf("a", "c"), FeedDay.YESTERDAY to listOf("b", "lost"), FeedDay.EARLIER to listOf("d")),
            feed.byDay(now, zone).map { (day, videos) -> day to videos.map { it.id } },
        )
        assertEquals(emptyList<Any>(), emptyList<VideoItem>().byDay(now, zone))
    }

    @Test fun filtersLeaveWhatTheySay() {
        val feed = listOf(video("new", 1), video("old", 100), video("half", 50), video("live", live = true))
        fun left(filter: SubsFilter) = feed.only(filter, watched = setOf("old", "half"), started = setOf("half"), nowSec = now, zone = zone).map { it.id }
        assertEquals(listOf("new", "old", "half", "live"), left(SubsFilter.ALL))
        assertEquals(listOf("new", "live"), left(SubsFilter.TODAY))
        assertEquals(listOf("new", "live"), left(SubsFilter.NOT_WATCHED))
        assertEquals(listOf("half"), left(SubsFilter.STARTED))
        assertEquals(listOf("live"), left(SubsFilter.LIVE))
    }
}
