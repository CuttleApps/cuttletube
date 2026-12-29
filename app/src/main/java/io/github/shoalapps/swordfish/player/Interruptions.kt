package io.github.shoalapps.swordfish.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.runtime.mutableStateListOf
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider

/** Something that can make the sound stop for a moment, in words for the person hearing it. */
enum class Interruption(val label: String) {
    PAUSED_ELSEWHERE("Paused by the headphones, notification or another control"),
    PLAYED_ELSEWHERE("Played by the headphones, notification or another control"),
    FOCUS_LOST("Another app took over the sound"),
    HEADPHONES_GONE("Paused because the headphones disconnected"),
    LOADING("Waited for more of the video to load"),
    LATE("The phone couldn't send the sound in time"),
    RESTARTED("The sound output started again"),
    FAILED("The sound output failed"),
    CONNECTED("Headphones or a speaker connected"),
    DISCONNECTED("Headphones or a speaker disconnected"),
}

/**
 * The last things that interrupted playback, to tell a fault in the app from one in the connection or the headphones.
 * Kept in memory only, without what was playing, and sent nowhere.
 */
class InterruptionLog(private val now: () -> Long = System::currentTimeMillis) {
    data class Entry(val what: Interruption, val atMs: Long, val times: Int = 1)

    /** Newest first. */
    val entries = mutableStateListOf<Entry>()

    fun add(what: Interruption) {
        val at = now()
        val last = entries.firstOrNull()
        // Sound that crackles can do this many times a second.
        if (last?.what == what && at - last.atMs < SAME_MS) entries[0] = last.copy(times = last.times + 1)
        else entries.add(0, Entry(what, at))
        while (entries.size > MOST) entries.removeAt(entries.lastIndex)
    }

    /** To paste into a message, oldest first. */
    fun text(time: (Long) -> String): String =
        entries.asReversed().joinToString("\n") { time(it.atMs) + "  " + it.what.label + if (it.times > 1) " (×${it.times})" else "" }

    companion object {
        const val MOST = 60
        private const val SAME_MS = 1000L
    }
}

@OptIn(UnstableApi::class)
object Interruptions {
    val log = InterruptionLog()

    /** Loading and new outputs are expected for a moment after a seek or a new video. */
    private const val EXPECTED_MS = 3000L

    /** Call once, when the player is made. */
    fun follow(player: ExoPlayer, context: Context) {
        var expectedUntil = 0L
        var ready = false
        fun expect() { expectedUntil = SystemClock.elapsedRealtime() + EXPECTED_MS }
        fun unexpected() = SystemClock.elapsedRealtime() > expectedUntil
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onMediaItemTransition(eventTime: AnalyticsListener.EventTime, mediaItem: MediaItem?, reason: Int) { ready = false; expect() }

            override fun onPositionDiscontinuity(eventTime: AnalyticsListener.EventTime, oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) expect()
            }

            override fun onPlayWhenReadyChanged(eventTime: AnalyticsListener.EventTime, playWhenReady: Boolean, reason: Int) {
                expect()
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) log.add(Interruption.FOCUS_LOST)
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) log.add(Interruption.HEADPHONES_GONE)
            }

            override fun onPlaybackSuppressionReasonChanged(eventTime: AnalyticsListener.EventTime, playbackSuppressionReason: Int) {
                if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) log.add(Interruption.FOCUS_LOST)
            }

            override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
                if (state == Player.STATE_BUFFERING && ready && player.playWhenReady && unexpected()) log.add(Interruption.LOADING)
                ready = state == Player.STATE_READY
            }

            override fun onAudioUnderrun(eventTime: AnalyticsListener.EventTime, bufferSize: Int, bufferSizeMs: Long, elapsedSinceLastFeedMs: Long) =
                log.add(Interruption.LATE)

            override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
                if (ready && unexpected()) log.add(Interruption.RESTARTED)
            }

            override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) = log.add(Interruption.FAILED)
        })
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        audio.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            // Android first lists what is connected already.
            private var listed = false
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                if (listed && added.any(::external)) log.add(Interruption.CONNECTED)
                listed = true
            }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
                if (removed.any(::external)) log.add(Interruption.DISCONNECTED)
            }
        }, Handler(Looper.getMainLooper()))
    }

    private val wireless = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 26 /* BLE headset */, 27 /* BLE speaker */)
    private val wired = setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, 22 /* USB headset */)
    private fun external(device: AudioDeviceInfo) = device.isSink && (device.type in wireless || device.type in wired)

    /** The player's usual parts, with more sound handed over ahead of time to Bluetooth, whose link can pause for a moment. */
    fun renderers(context: Context): DefaultRenderersFactory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                .setAudioTrackBufferSizeProvider(Ahead(context))
                .build()
    }

    private class Ahead(private val context: Context) : DefaultAudioSink.AudioTrackBufferSizeProvider {
        private val usual = DefaultAudioSink.AudioTrackBufferSizeProvider.DEFAULT
        private val longer = DefaultAudioTrackBufferSizeProvider.Builder().setTargetPcmBufferDurationUs(1_000_000).build()

        override fun getBufferSizeInBytes(
            minBufferSizeInBytes: Int, encoding: Int, outputMode: Int, pcmFrameSize: Int, sampleRate: Int, bitrate: Int, maxAudioTrackPlaybackSpeed: Double,
        ): Int {
            val outputs = context.getSystemService(AudioManager::class.java)?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
            val provider = if (outputs.any { it.type in wireless }) longer else usual
            return provider.getBufferSizeInBytes(minBufferSizeInBytes, encoding, outputMode, pcmFrameSize, sampleRate, bitrate, maxAudioTrackPlaybackSpeed)
        }
    }
}
