package io.github.shoalapps.swordfish

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket

/** A video that is still on its way can be paused, and carries on with another tap. */
class BufferingPauseTest : TubeTest() {
    private val vm get() = PlayerHolder.viewModel

    @Test fun aTapWhileBufferingPauses() {
        // Takes the call and says nothing, so the player stays on hold.
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { silent ->
            compose.runOnUiThread {
                vm.player.setMediaItem(MediaItem.fromUri("https://127.0.0.1:${silent.localPort}/video.mp4"))
                vm.player.prepare()
                vm.player.play()
            }
            compose.waitUntil(3_000) { compose.runOnUiThread { vm.buffering } }
            compose.runOnUiThread {
                assertEquals(Player.STATE_BUFFERING, vm.player.playbackState)
                vm.togglePlay()
                assertFalse("still going to play", vm.player.playWhenReady)
                assertFalse("still shown as buffering", vm.waiting)
                vm.togglePlay()
                assertTrue("didn't carry on", vm.player.playWhenReady)
                assertTrue(vm.waiting)
            }
        }
    }

    @Test fun aTapBeforeTheVideoIsFoundPauses() {
        compose.runOnUiThread {
            vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ")
            assertTrue("loading", vm.waiting)
            vm.togglePlay()
            assertFalse(vm.waiting)
            vm.togglePlay()
            assertTrue(vm.waiting)
            vm.close()
        }
    }
}
