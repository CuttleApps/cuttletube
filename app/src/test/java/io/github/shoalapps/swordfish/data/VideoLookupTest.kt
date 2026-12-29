package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Runs the real extractor against made-up answers, so a change in how it asks shows up here. */
class VideoLookupTest {
    private val id = "dQw4w9WgXcQ"
    private val asked = CopyOnWriteArrayList<String>()
    private val visitors = VideoLookup.Visitors { 0L }
    private val threads = Executors.newCachedThreadPool()
    /** What to do before answering a request of this kind, such as waiting. */
    private var before: (String) -> Unit = {}

    private fun kind(request: Request) = when {
        "googleapis.com/youtubei/v1/player" in request.url() -> "streams"
        "/player" in request.url() -> "details"
        "/next" in request.url() -> "suggestions"
        "/visitor_id" in request.url() -> "visitor"
        else -> "other"
    }

    private val streams = """{"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"$id","title":"A cuttlefish hunts",
        "lengthSeconds":"212","channelId":"UCuAXFkgsw1L7xaCfnd5JJOw","author":"Reef","viewCount":"1234",
        "thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/a.jpg","width":120,"height":90}]}},
        "streamingData":{"adaptiveFormats":[
        {"itag":137,"url":"https://r1.googlevideo.com/videoplayback?itag=137","mimeType":"video/mp4; codecs=\"avc1.640028\"","bitrate":3000000,"width":1920,"height":1080,"contentLength":"9000000","qualityLabel":"1080p","fps":30,"approxDurationMs":"212000"},
        {"itag":140,"url":"https://r1.googlevideo.com/videoplayback?itag=140","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":130000,"averageBitrate":129000,"contentLength":"3000000","audioSampleRate":"44100","audioChannels":2,"approxDurationMs":"212000"}]}}"""
    private val details = """{"videoDetails":{"videoId":"$id","thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/b.jpg","width":1280,"height":720}]}},
        "microformat":{"playerMicroformatRenderer":{"category":"Animals","uploadDate":"2024-05-01T10:00:00-07:00"}}}"""
    private val suggestions = """{"contents":{"twoColumnWatchNextResults":{"results":{"results":{"contents":[
        {"videoPrimaryInfoRenderer":{"title":{"runs":[{"text":"A cuttlefish hunts"}]},"viewCount":{"videoViewCountRenderer":{"viewCount":{"simpleText":"1,234 views"}}}}},
        {"videoSecondaryInfoRenderer":{"attributedDescription":{"content":"Filmed on a night dive"}}}]}}}}}"""

    @Before fun setUp() = NewPipe.init(object : Downloader() {
        override fun execute(request: Request): Response = VideoLookup.asking()?.answer(request, ::fetch) ?: fetch(request)

        private fun fetch(request: Request): Response {
            val kind = kind(request)
            asked += kind
            before(kind)
            val body = when (kind) {
                "streams" -> streams
                "details" -> details
                "suggestions" -> suggestions
                "visitor" -> """{"responseContext":{"visitorData":"CgtvisitorDataForSomeoneNotSignedIn"}}"""
                // The version of YouTube's site, which the extractor reads once.
                else -> "[[0,0,[[[" + "0,".repeat(16) + "\"2.20260101.00.00\"]]]]]"
            }
            return Response(200, "", mapOf("Content-Type" to listOf("application/json")), body, request.url())
        }
    })

    private fun lookup() = VideoLookup(id, visitors)
    private fun VideoLookup.all() = everything { work -> threads.execute(work) }
    private fun count(kind: String) = asked.count { it == kind }

    @Test fun playingNeedsOnlyTheStreams() {
        val info = lookup().streams()
        assertEquals("A cuttlefish hunts", info.name)
        assertEquals("Reef", info.uploaderName)
        assertEquals(212, info.duration)
        assertEquals(listOf("1080p"), info.videoOnlyStreams.map { it.getResolution() })
        assertEquals(1, info.audioStreams.size)
        assertEquals(0, count("details") + count("suggestions"))
    }

    @Test fun theRestIsAskedForAtTheSameTime() {
        // Nobody gets an answer until all three have asked, so one after the other would never finish.
        val everyone = CountDownLatch(3)
        before = { if (it in setOf("streams", "details", "suggestions")) { everyone.countDown(); if (!everyone.await(20, TimeUnit.SECONDS)) throw IOException("asked one by one") } }
        val info = lookup().all()
        assertEquals("Filmed on a night dive", info.description.content)
        assertEquals("Animals", info.category)
        assertEquals(listOf(1, 1, 1), listOf("streams", "details", "suggestions").map(::count))
    }

    @Test fun bothTogetherAskForNothingTwice() {
        val lookup = lookup()
        val quick = threads.submit<String> { lookup.streams().name }
        assertEquals("Animals", lookup.all().category)
        assertEquals("A cuttlefish hunts", quick.get(20, TimeUnit.SECONDS))
        assertEquals(listOf(1, 1, 1), listOf("streams", "details", "suggestions").map(::count))
    }

    @Test fun theVisitorNumberIsKeptBetweenVideosUntilOneIsRefused() {
        lookup().streams(); lookup().streams()
        assertEquals(1, count("visitor"))
        visitors.forget()
        lookup().streams()
        assertEquals(2, count("visitor"))
    }

    @Test fun aFailureReachesWhoeverAsked() {
        before = { if (it == "streams") throw IOException("no signal") }
        val lookup = lookup()
        val failures = listOf(runCatching { lookup.streams() }, runCatching { lookup.all() }).map { it.exceptionOrNull() }
        assertTrue("$failures", failures.all { it is IOException && it.message == "no signal" })
        assertEquals(1, count("streams"))
    }

    @Test fun otherRequestsAreLeftAlone() {
        lookup().streams()
        assertEquals(null, VideoLookup.asking())
    }
}
