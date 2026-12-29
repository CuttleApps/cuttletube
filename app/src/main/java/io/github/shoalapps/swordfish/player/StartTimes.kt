package io.github.shoalapps.swordfish.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How long videos took from the tap to the first picture, for Developer settings. Kept until the app closes. */
class StartTimes(private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() }) {
    /** [foundMs] is how much of [shownMs] went on finding the video's streams. */
    data class Start(val foundMs: Long, val shownMs: Long)

    private val _recent = MutableStateFlow<List<Start>>(emptyList())
    /** Latest first. */
    val recent: StateFlow<List<Start>> = _recent
    private var tappedAt = 0L
    private var foundAt = 0L

    fun tapped() { tappedAt = now(); foundAt = 0 }
    fun found() { if (tappedAt > 0 && foundAt == 0L) foundAt = now() }
    fun shown() {
        // A longer one means the screen was off, or the app was somewhere else.
        if (tappedAt > 0 && foundAt > 0 && now() - tappedAt < 30_000) _recent.value = (listOf(Start(foundAt - tappedAt, now() - tappedAt)) + _recent.value).take(20)
        forget()
    }
    /** Paused, failed or played without a picture, so the time would mean nothing. */
    fun forget() { tappedAt = 0; foundAt = 0 }

    companion object {
        val app = StartTimes()
        /** "0.84" for 840 milliseconds. */
        fun seconds(ms: Long): String = String.format(java.util.Locale.getDefault(), "%.2f", ms / 1000.0)
    }
}
