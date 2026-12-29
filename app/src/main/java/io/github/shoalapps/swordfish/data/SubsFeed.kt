package io.github.shoalapps.swordfish.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The headings of the Subscriptions and History pages, newest first. */
enum class FeedDay(val label: String) {
    TODAY("Today"), YESTERDAY("Yesterday"), WEEK("This week"), MONTH("This month"), EARLIER("Earlier")
}

/** Which videos the Subscriptions page shows. */
enum class SubsFilter(val label: String) {
    ALL("All"), TODAY("Today"), NOT_WATCHED("Not watched"), STARTED("Started"), LIVE("Live")
}

private val ago = Regex("""(\d+)\s+(second|minute|hour|day|week|month|year)s?\s+ago""", RegexOption.IGNORE_CASE)
private val unitSeconds = mapOf(
    "second" to 1L, "minute" to 60L, "hour" to 3_600L, "day" to 86_400L, "week" to 7 * 86_400L, "month" to 30 * 86_400L, "year" to 365 * 86_400L,
)

private val shortAgo = Regex("""(\d+)\s?(s|sec|m|min|h|hr|d|w|wk|mo|y|yr) ago""")
private val shortUnits = mapOf(
    "s" to "second", "sec" to "second", "m" to "minute", "min" to "minute", "h" to "hour", "hr" to "hour",
    "d" to "day", "w" to "week", "wk" to "week", "mo" to "month", "y" to "year", "yr" to "year",
)

/** YouTube writes "7d ago" in some lists and "7 days ago" in others. This makes them all the long kind. */
fun spellOutAgo(text: String): String = shortAgo.replace(text) { m ->
    val (n, unit) = m.destructured
    "$n ${shortUnits.getValue(unit)}${if (n == "1") "" else "s"} ago"
}

/** The 3 and the "day" of "3 days ago", or null when the text isn't that. */
fun agoParts(text: String): Pair<Long, String>? =
    ago.find(spellOutAgo(text))?.let { m -> m.groupValues[1].toLongOrNull()?.let { it to m.groupValues[2].lowercase() } }

/** When a video went up, as closely as "3 hours ago" can tell. Null for words in another language. */
internal fun VideoItem.uploadedAround(nowSec: Long): Long? = uploadedEpoch ?: parseIsoEpoch(uploaded) ?: 
    uploaded?.let(::agoParts)?.let { (n, unit) -> nowSec - n * unitSeconds.getValue(unit) }

/** The heading a video belongs under, or null when nothing says when it went up. */
fun VideoItem.feedDay(nowSec: Long, zone: ZoneId = ZoneId.systemDefault()): FeedDay? {
    if (isLive) return FeedDay.TODAY
    return dayOf(uploadedAround(nowSec) ?: return null, nowSec, zone)
}

/** The heading for something that happened at [at]. */
fun dayOf(at: Long, nowSec: Long, zone: ZoneId = ZoneId.systemDefault()): FeedDay {
    fun date(sec: Long) = Instant.ofEpochSecond(sec).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(date(at), date(nowSec))
    return when {
        days <= 0 -> FeedDay.TODAY
        days == 1L -> FeedDay.YESTERDAY
        days < 7 -> FeedDay.WEEK
        days < 30 -> FeedDay.MONTH
        else -> FeedDay.EARLIER
    }
}

/**
 * The feed under its headings, each in the feed's own order. A video that doesn't say when it went up stays
 * with the one before it. Those at the very top, with none before them, come first without a heading.
 */
fun List<VideoItem>.byDay(nowSec: Long, zone: ZoneId = ZoneId.systemDefault()): List<Pair<FeedDay?, List<VideoItem>>> {
    var last: FeedDay? = null
    return groupBy { v -> (v.feedDay(nowSec, zone) ?: last).also { last = it } }
        .toList().sortedBy { (day, _) -> day?.ordinal ?: -1 }
}

/** What [show] leaves of the feed. [watched] and [started] are video ids. */
fun List<VideoItem>.only(
    show: SubsFilter, watched: Set<String>, started: Set<String>, nowSec: Long, zone: ZoneId = ZoneId.systemDefault(),
): List<VideoItem> = when (show) {
    SubsFilter.ALL -> this
    SubsFilter.TODAY -> filter { it.feedDay(nowSec, zone) == FeedDay.TODAY }
    SubsFilter.NOT_WATCHED -> filter { it.id !in watched }
    SubsFilter.STARTED -> filter { it.id in started }
    SubsFilter.LIVE -> filter { it.isLive }
}

/**
 * This feed with [others] put in by date. It keeps its own order, which may be YouTube's and only says
 * roughly when each video went up.
 */
fun List<VideoItem>.withByDate(others: List<VideoItem>, nowSec: Long): List<VideoItem> {
    val waiting = ArrayDeque(others.sortedByDescending { it.uploadedAround(nowSec) ?: 0 })
    return buildList {
        for (video in this@withByDate) {
            val at = if (video.isLive) null else video.uploadedAround(nowSec)
            if (at != null) while (waiting.isNotEmpty() && (waiting.first().uploadedAround(nowSec) ?: 0) > at) add(waiting.removeFirst())
            add(video)
        }
        addAll(waiting)
    }.distinctBy { it.id }
}
