package io.github.shoalapps.swordfish.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.NetworkPolicy
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.onYouTube
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Gets videos ready before they're tapped: where their streams are and, on Wi-Fi, their first few
 * seconds. Only for videos that have stayed on screen a moment, and only so many a minute, because
 * YouTube turns away anyone who asks too often.
 */
object Ahead {
    private val lookups = Allowance(4, 10_000)
    private val beginnings = Allowance(2, 15_000)
    private val oneAtATime = Mutex()

    /** [video] has been on screen for a moment. */
    fun seen(video: VideoItem) {
        val most = NetworkPace.preloadCount()
        if (most == 0 || !worthwhile(video) || !NetworkPolicy.backgroundAllowed()) return
        // One at a time on mobile data; a few together otherwise.
        if (!lookups.take(android.os.SystemClock.elapsedRealtime(), if (most == 1) 1 else 4)) return
        AppGraph.scope.launch { prepare(video.id, beginnings.take(android.os.SystemClock.elapsedRealtime(), 2)) }
    }

    /** [video] plays after this one, so it's fetched whatever else is going on. */
    fun next(video: VideoItem) {
        if (worthwhile(video)) AppGraph.scope.launch { prepare(video.id, NetworkPace.hasRoomForDownload(NetworkPace.speedBps(), NetworkPace.mediaBps)) }
    }

    private fun worthwhile(video: VideoItem) = video.onYouTube && !video.isLive && AppGraph.offline.local(video.id) == null

    private suspend fun prepare(id: String, beginning: Boolean) {
        val info = AppGraph.repo.ready(id) ?: return
        if (!beginning || NetworkPolicy.metered()) return
        val choice = StreamPicker.pick(info, NetworkPolicy.quality())
        if (choice.hls == null) oneAtATime.withLock { SkipAware.fetchStart(listOfNotNull(choice.audio, choice.video)) }
    }

    /** [most] at once, then one more every [everyMs]. */
    class Allowance(private val most: Int, private val everyMs: Long) {
        private var used = 0.0
        private var atMs = 0L

        /** Uses one up if there's one left, keeping within [limit] at once where that's lower. */
        @Synchronized fun take(nowMs: Long, limit: Int = most): Boolean {
            used = (used - (nowMs - atMs).toDouble() / everyMs).coerceAtLeast(0.0)
            atMs = nowMs
            if (used > minOf(limit, most) - 1) return false
            used++
            return true
        }
    }
}

/** Gets [video] ready once it has rested on screen, but not while it's being scrolled past. */
@Composable
fun ReadyWhenSeen(video: VideoItem) = LaunchedEffect(video.id) {
    delay(700)
    Ahead.seen(video)
}
