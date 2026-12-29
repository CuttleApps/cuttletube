package io.github.shoalapps.swordfish

import androidx.test.platform.app.InstrumentationRegistry
import io.github.shoalapps.swordfish.data.NewPipeDownloader
import io.github.shoalapps.swordfish.data.VideoLookup
import io.github.shoalapps.swordfish.player.PlayerHolder
import io.github.shoalapps.swordfish.player.StartTimes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** A YouTube video plays as soon as its streams are known, and the rest of its page arrives while it does. */
class EarlyStartTest : TubeTest() {
    private val vm get() = PlayerHolder.viewModel
    private val id = "cuttlefish1"
    private val restMayCome = CountDownLatch(1)
    private var restWorks = true
    private val real = NewPipeDownloader(AppGraph.http)
    private val server = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))

    /** Answers for YouTube when a video is being looked up, and leaves everything else alone. */
    private val pretend = object : Downloader() {
        override fun execute(request: Request): Response = VideoLookup.asking()?.answer(request, ::made) ?: real.execute(request)

        private fun made(request: Request): Response {
            val url = request.url()
            val body = when {
                "visitor_id" in url -> """{"responseContext":{"visitorData":"CgtzomeoneNotSignedInAtAll"}}"""
                "googleapis.com" in url -> """{"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"$id","title":"A cuttlefish hunts","lengthSeconds":"60","channelId":"UCuAXFkgsw1L7xaCfnd5JJOw","author":"Reef"},
                    "streamingData":{"formats":[{"itag":18,"url":"http://127.0.0.1:${server.localPort}/video.mp4","mimeType":"video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"","bitrate":500000,"width":640,"height":360,"qualityLabel":"360p"}]}}"""
                "/player" in url || "/next" in url -> {
                    restMayCome.await(60, TimeUnit.SECONDS)
                    if (!restWorks) throw IOException("The rest didn't come")
                    if ("/player" in url) """{"videoDetails":{"videoId":"$id"},"microformat":{"playerMicroformatRenderer":{"category":"Animals"}}}"""
                    else """{"contents":{"twoColumnWatchNextResults":{"results":{"results":{"contents":[{"videoSecondaryInfoRenderer":{"attributedDescription":{"content":"Filmed on a night dive"}}}]}}}}}"""
                }
                else -> "[[0,0,[[[" + "0,".repeat(16) + "\"2.20260101.00.00\"]]]]]"
            }
            return Response(200, "", mapOf("Content-Type" to listOf("application/json")), body, url)
        }
    }

    @Before fun pretendToBeYouTube() {
        NewPipe.init(pretend, NewPipe.getPreferredLocalization(), NewPipe.getPreferredContentCountry())
        val video = InstrumentationRegistry.getInstrumentation().context.assets.open("swipe.mp4").use { it.readBytes() }
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val call = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    runCatching {
                        call.use {
                            val lines = generateSequence(it.getInputStream().bufferedReader()::readLine).takeWhile(String::isNotEmpty).toList()
                            val from = lines.firstNotNullOfOrNull { l -> Regex("(?i)range: bytes=(\\d+)-.*").matchEntire(l) }?.groupValues?.get(1)?.toInt() ?: 0
                            val out = it.getOutputStream()
                            out.write("HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\nContent-Range: bytes $from-${video.size - 1}/${video.size}\r\nContent-Length: ${video.size - from}\r\nConnection: close\r\n\r\n".toByteArray())
                            out.write(video, from, video.size - from)
                            out.flush()
                        }
                    }
                }
            }
        }
    }

    @After fun backToYouTube() {
        restMayCome.countDown()
        compose.runOnUiThread { vm.close() }
        AppGraph.repo.forget("https://www.youtube.com/watch?v=$id")
        NewPipe.init(real, NewPipe.getPreferredLocalization(), NewPipe.getPreferredContentCountry())
        server.close()
    }

    private fun openAndSee() {
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=$id") }
        compose.waitUntil(20_000) { compose.runOnUiThread { vm.firstFrame || vm.error != null } }
        assertEquals(null, compose.runOnUiThread { vm.error })
    }

    @Test fun thePictureDoesNotWaitForTheRest() {
        val before = StartTimes.app.recent.value
        openAndSee()
        compose.runOnUiThread {
            assertTrue("the rest had already arrived", vm.describing)
            assertFalse(vm.loading)
            assertEquals("A cuttlefish hunts", vm.current?.title)
            assertTrue("the start wasn't timed", StartTimes.app.recent.value != before)
        }
        val playing = compose.runOnUiThread { vm.player.currentMediaItem }
        restMayCome.countDown()
        compose.waitUntil(20_000) { compose.runOnUiThread { !vm.describing } }
        compose.runOnUiThread {
            assertEquals("Filmed on a night dive", vm.info?.description?.content)
            assertEquals("Animals", vm.info?.category)
            assertTrue("it started over", vm.firstFrame && vm.player.currentMediaItem === playing)
        }
    }

    @Test fun itPlaysOnWhenTheRestNeverComes() {
        restWorks = false
        openAndSee()
        restMayCome.countDown()
        compose.waitUntil(30_000) { compose.runOnUiThread { !vm.describing } }
        compose.runOnUiThread {
            assertEquals(null, vm.error)
            assertEquals("A cuttlefish hunts", vm.current?.title)
            assertTrue(vm.firstFrame)
        }
    }
}
