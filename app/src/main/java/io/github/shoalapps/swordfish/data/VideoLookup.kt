package io.github.shoalapps.swordfish.data

import com.grack.nanojson.JsonWriter
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.YoutubeStreamHelper
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask

/**
 * Finds out about one YouTube video without making anyone wait for more than they need.
 *
 * The extractor asks YouTube for a video's streams, then its dates and pictures, then its description
 * and suggestions, one after the other, though the first answer is enough to start playing. So this
 * runs it twice: [streams] stops after the first answer, while [everything] asks for all three at the
 * same time. Each request is only made once, whichever of the two needs it first.
 */
class VideoLookup(private val id: String, private val visitors: Visitors = Visitors) {
    private val answers = ConcurrentHashMap<String, FutureTask<Response>>()
    private val url get() = "https://www.youtube.com/watch?v=$id"

    /** Enough to play the video: its streams, captions, title, length and whose it is. */
    fun streams(): StreamInfo = asked(streamsOnly = true) { StreamInfo.getInfo(ServiceList.YouTube, url) }

    /** The whole of it. [alongside] runs a piece of work at the same time as the others. */
    fun everything(alongside: (() -> Unit) -> Unit): StreamInfo {
        // What these find is thrown away here. The extractor gets the same answers when it asks.
        alongside { runCatching { asked(false) { details() } } }
        alongside { runCatching { asked(false) { suggestions() } } }
        return asked(streamsOnly = false) { StreamInfo.getInfo(ServiceList.YouTube, url) }
    }

    /** Everything is known, so what YouTube sent for the page can go. */
    fun finished() { answers.keys.removeAll { it != STREAMS } }

    private fun details() {
        val yt = ServiceList.YouTube
        YoutubeStreamHelper.getWebMetadataPlayerResponse(yt.localization, yt.contentCountry, id)
    }

    private fun suggestions() {
        val yt = ServiceList.YouTube
        // Exactly what the extractor sends, or its own request wouldn't be recognised as the same one.
        val body = YoutubeParsingHelper.prepareDesktopJsonBuilder(yt.localization, yt.contentCountry)
            .value("videoId", id).value("contentCheckOk", true).value("racyCheckOk", true).done()
        YoutubeParsingHelper.getJsonPostResponse("next", JsonWriter.string(body).toByteArray(), yt.localization)
    }

    private fun <T> asked(streamsOnly: Boolean, work: () -> T): T {
        val before = current.get()
        current.set(Asking(this, streamsOnly))
        try { return work() } finally { current.set(before) }
    }

    /** Who is asking on this thread. [streamsKnown] once YouTube has sent the streams. */
    class Asking internal constructor(private val lookup: VideoLookup, private val streamsOnly: Boolean) {
        private var streamsKnown = false

        /** Answers the extractor's [request], going to YouTube through [fetch] only when it has to. */
        fun answer(request: Request, fetch: (Request) -> Response): Response {
            val address = request.url()
            if (streamsOnly && streamsKnown) {
                if (address.contains(SUGGESTIONS)) return Response(200, "", emptyMap(), NOTHING, address)
                if (address.contains(PLAYER) || address.contains(VISITOR)) throw IOException("Not needed to play the video")
            }
            val key = lookup.keyOf(request)
            val visitor = address.contains(VISITOR)
            if (visitor) lookup.visitors[key]?.let { return it }
            val task = FutureTask(Callable { fetch(request) })
            // Whoever comes second waits for the first one's answer.
            val shared = lookup.answers.putIfAbsent(key, task) ?: task
            shared.run()
            val response = try { shared.get() } catch (e: ExecutionException) {
                // The dates or suggestions may come through on another try.
                if (key != STREAMS) lookup.answers.remove(key, shared)
                throw e.cause ?: e
            }
            if (visitor) lookup.visitors[key] = response
            if (address.contains(STREAMS)) streamsKnown = true
            return response
        }
    }

    private fun keyOf(request: Request): String {
        val address = request.url()
        // This one carries a random number each time, and asks for the same thing.
        if (address.contains(STREAMS)) return STREAMS
        return address + "\n" + request.dataToSend()?.let { String(it) }.orEmpty()
    }

    /**
     * The visitor number YouTube gives to someone who isn't signed in, asked for before every video
     * by the extractor. A browser keeps its own for months; this keeps one for half an hour.
     */
    open class Visitors(private val now: () -> Long = System::currentTimeMillis) {
        private val known = ConcurrentHashMap<String, Pair<Long, Response>>()
        operator fun get(key: String): Response? = known[key]?.takeIf { now() - it.first < KEEP_MS }?.second
        operator fun set(key: String, response: Response) {
            if (response.responseCode() == 200) known[key] = now() to response
        }
        /** YouTube refused a video, so the next one starts afresh. */
        fun forget() = known.clear()

        companion object : Visitors() { private const val KEEP_MS = 30 * 60_000L }
    }

    companion object {
        private val current = ThreadLocal<Asking?>()

        /** The lookup this thread is working for, if any. */
        fun asking(): Asking? = current.get()

        /** The streams come from their own address, unlike the dates and pictures. */
        private const val STREAMS = "youtubei.googleapis.com/youtubei/v1/player"
        private const val PLAYER = "/youtubei/v1/player"
        private const val SUGGESTIONS = "/youtubei/v1/next"
        private const val VISITOR = "/youtubei/v1/visitor_id"
        /** An empty answer. Anything under 50 characters is taken for a fault. */
        private const val NOTHING = "{\"left\":\"for when the rest of the video's page is looked up\"}"
    }
}
