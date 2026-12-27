package io.github.shoalapps.swordfish.data

import java.text.Collator

/** Ways to put a playlist in order. Videos that compare the same keep their places. */
enum class PlaylistSort(val label: String) {
    TITLE("Title"), CHANNEL("Channel"), SHORTEST("Shortest first"), LONGEST("Longest first"), REVERSED("Reverse order");

    fun apply(videos: List<VideoItem>): List<VideoItem> {
        // Letters with accents go where a reader of the phone's language expects them.
        val words = Collator.getInstance()
        return when (this) {
            TITLE -> videos.sortedWith { a, b -> words.compare(a.title, b.title) }
            CHANNEL -> videos.sortedWith { a, b -> words.compare(a.channelName, b.channelName) }
            // A video that doesn't say how long it is goes last either way.
            SHORTEST -> videos.sortedBy { if (it.durationSec > 0) it.durationSec else Long.MAX_VALUE }
            LONGEST -> videos.sortedByDescending { it.durationSec }
            REVERSED -> videos.reversed()
        }
    }
}

/** The videos in the history that weren't left partway. */
fun watchedIds(history: List<VideoItem>, positions: List<WatchPosition>): Set<String> =
    history.mapTo(HashSet()) { it.id } -
        positions.filterNot { WatchPositions.finished(it.positionMs, it.durationMs) }.mapTo(HashSet()) { it.video.id }
