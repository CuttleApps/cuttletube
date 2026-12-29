package io.github.shoalapps.swordfish

import android.view.View
import android.view.ViewGroup
import androidx.media3.common.Player
import androidx.media3.exoplayer.source.SilenceMediaSource
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.Test

class ScreenAwakeTest : TubeTest() {
    private fun keepsScreenOn(): Boolean {
        fun hasFlag(view: View): Boolean = view.keepScreenOn ||
            (view is ViewGroup && (0 until view.childCount).any { hasFlag(view.getChildAt(it)) })
        return compose.activity.window.decorView.let(::hasFlag)
    }

    @Test fun playingKeepsScreenAwakeAndPausingReleasesIt() {
        compose.runOnUiThread {
            PlayerHolder.player.apply {
                setMediaSource(SilenceMediaSource.Factory().setDurationUs(30_000_000).createMediaSource())
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                play()
            }
        }
        compose.waitUntil(10_000) { compose.runOnUiThread { PlayerHolder.player.isPlaying && keepsScreenOn() } }
        compose.runOnUiThread { PlayerHolder.player.pause() }
        compose.waitUntil(5_000) { compose.runOnUiThread { !keepsScreenOn() } }
        compose.runOnUiThread { PlayerHolder.player.repeatMode = Player.REPEAT_MODE_OFF }
    }

    @Test fun loadingKeepsScreenAwakeToo() {
        compose.runOnUiThread {
            PlayerHolder.player.apply {
                // Never gets anything to play, so it stays at loading.
                setMediaSource(androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory { StuckSource() }
                    .createMediaSource(androidx.media3.common.MediaItem.fromUri("stuck://video")))
                prepare()
                play()
            }
        }
        compose.waitUntil(10_000) { compose.runOnUiThread { !PlayerHolder.player.isPlaying && keepsScreenOn() } }
        compose.runOnUiThread { PlayerHolder.player.stop() }
        compose.waitUntil(5_000) { compose.runOnUiThread { !keepsScreenOn() } }
    }

    private class StuckSource : androidx.media3.datasource.BaseDataSource(true) {
        override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
            try { Thread.sleep(60_000) } catch (_: InterruptedException) { throw java.io.InterruptedIOException() }
            throw java.io.IOException("Still nothing")
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int) = -1
        override fun getUri(): android.net.Uri? = null
        override fun close() = Unit
    }
}
