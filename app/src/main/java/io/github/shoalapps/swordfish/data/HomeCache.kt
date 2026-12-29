package io.github.shoalapps.swordfish.data

import io.github.shoalapps.swordfish.AppGraph
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File

/** The last Home feed, kept on this phone so the app opens onto videos while new ones load. */
@Serializable
data class SavedHome(val key: Int, val savedAtMs: Long, val videos: List<VideoItem>, val shorts: List<VideoItem> = emptyList()) {
    /** Only for the same account and feed, and not once it's a day old. */
    fun usable(key: Int, nowMs: Long) = this.key == key && videos.isNotEmpty() && nowMs - savedAtMs in 0..MAX_AGE_MS

    companion object { const val MAX_AGE_MS = 24 * 3600_000L }
}

/** Keeps the first [most] videos of a feed in a file. */
open class FeedCache(private val name: String, private val most: Int) {
    private val file get() = File(AppGraph.app.cacheDir, name)

    @Synchronized fun read(key: Int): SavedHome? = runCatching {
        json.decodeFromString<SavedHome>(file.readText()).takeIf { it.usable(key, System.currentTimeMillis()) }
    }.getOrNull()

    @Synchronized fun write(key: Int, videos: List<VideoItem>, shorts: List<VideoItem> = emptyList()) {
        runCatching { file.writeText(json.encodeToString(SavedHome(key, System.currentTimeMillis(), videos.take(most), shorts))) }
    }

    @Synchronized fun clear() { file.delete() }
}

/** The same for Subscriptions. */
object SubsCache : FeedCache("subscriptions.json", 60) {
    /** The saved videos that still belong there: signed out, only those of channels you still follow. */
    fun stillFollowed(saved: List<VideoItem>, subs: List<Sub>, signedIn: Boolean): List<VideoItem> {
        if (signedIn) return saved
        val urls = subs.mapTo(HashSet()) { it.url }
        return saved.filter { it.channelUrl in urls }
    }
}

object HomeCache : FeedCache("home.json", 30) {

    /**
     * What Home shows when new videos arrive over saved ones. At the top they take over; further
     * down they follow on, so nothing moves under your finger.
     */
    fun merge(saved: List<VideoItem>, fresh: List<VideoItem>, scrolled: Boolean): List<VideoItem> {
        if (!scrolled) return fresh
        val have = saved.map { it.id }.toSet()
        return saved + fresh.filterNot { it.id in have }
    }
}
