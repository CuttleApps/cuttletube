package io.github.shoalapps.swordfish.data

import java.time.Instant
import java.time.ZoneId

/** How much of the history to clear. */
enum class HistoryRange(val label: String) {
    HOUR("The last hour"), TODAY("Today"), ALL("Everything");

    /** Whether a video watched at [atMs] goes. A video from before the app noted the time only goes with everything. */
    fun covers(atMs: Long?, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean = when (this) {
        ALL -> true
        HOUR -> atMs != null && atMs >= nowMs - 3_600_000
        TODAY -> atMs != null && atMs >= Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    }
}

/**
 * The history under the days its videos were watched, in its own order. [times] is when, by video id, in milliseconds.
 * Videos from before the app noted the time come last, under Earlier, or without a heading when there are only those.
 */
fun List<VideoItem>.byDayWatched(
    times: Map<String, Long>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault(),
): List<Pair<FeedDay?, List<VideoItem>>> {
    if (isEmpty()) return emptyList()
    if (none { it.id in times }) return listOf(null to this)
    return groupBy { v -> times[v.id]?.let { dayOf(it / 1000, nowMs / 1000, zone) } ?: FeedDay.EARLIER }
        .toList().sortedBy { (day, _) -> day.ordinal }
}
