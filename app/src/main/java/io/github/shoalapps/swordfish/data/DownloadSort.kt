package io.github.shoalapps.swordfish.data

import java.text.Collator

/** Ways to look through the downloads. The list itself is stored oldest first. */
enum class DownloadSort(val label: String) {
    NEWEST("Newest first"), LARGEST("Largest first"), TITLE("Title");

    /** [sizes] is in bytes, by video id; a download that isn't finished has none, and goes last by size. */
    fun apply(downloads: List<OfflineVideo>, sizes: Map<String, Long>): List<OfflineVideo> {
        val newest = downloads.reversed()
        return when (this) {
            NEWEST -> newest
            LARGEST -> newest.sortedByDescending { sizes[it.video.id] ?: 0 }
            TITLE -> Collator.getInstance().let { words -> newest.sortedWith { a, b -> words.compare(a.video.title, b.video.title) } }
        }
    }
}
