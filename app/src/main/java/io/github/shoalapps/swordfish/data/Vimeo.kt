package io.github.shoalapps.swordfish.data

import io.github.shoalapps.swordfish.Addresses
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.Frameset
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.SubtitlesStream

/** Vimeo, or the video's owner, keeps this one to Vimeo's own player. [title] and [by] are blank when it doesn't say. */
class VimeoOnly(val title: String = "", val by: String = "") : Exception("This video only plays in Vimeo's own player.")

/**
 * Vimeo videos in the app's own player. Only those anyone may watch and put on their own page: a video that is
 * copy-protected, behind a password or kept to certain sites goes to Vimeo's player, which knows what to do with it.
 */
object Vimeo {
    suspend fun stream(http: OkHttpClient, link: SiteLink): StreamInfo = coroutineScope {
        // The words under the video come from elsewhere, and aren't worth waiting long for.
        val details = async { withTimeoutOrNull(2_500) { VimeoCreators.details(http, link) } }
        try {
            val info = settings(http, link)
            details.await()?.let { info.add(it) }
            info
        } finally {
            details.cancel()
        }
    }

    private fun StreamInfo.add(details: VimeoDetails) {
        description = Description(details.description, Description.Type.HTML)
        textualUploadDate = details.video.uploaded
        viewCount = details.video.views
        likeCount = details.likes
    }

    private suspend fun settings(http: OkHttpClient, link: SiteLink): StreamInfo = withContext(Dispatchers.IO) {
        // Vimeo asks which site its player is on.
        val request = Request.Builder().url(link.player).header("Referer", Addresses.WEBSITE).build()
        http.newCall(request).execute().use { answer ->
            // A refusal is about this video. Anything else may pass.
            if (answer.code in 400..499) throw VimeoOnly()
            if (!answer.isSuccessful) throw java.io.IOException("Vimeo answered ${answer.code}")
            parse(link, answer.body?.string().orEmpty())
        }
    }

    /** Reads what the page tells its own player. */
    fun parse(link: SiteLink, page: String): StreamInfo {
        val config = config(page) ?: throw VimeoOnly()
        val video = config.obj("video")
        val request = config.obj("request")
        val title = video.text("title").orEmpty()
        val by = video.obj("owner").text("name").orEmpty()
        val open = video.text("embed_permission") == "public" && !request.has("drm") && !video.has("live_event") &&
            // Pictures all around you need a player that can turn.
            (video["spatial"] as? JsonPrimitive)?.let { it.intOrNull ?: if (it.booleanOrNull == true) 1 else 0 } in listOf(null, 0)
        val hls = request.obj("files").obj("hls")
        val servers = hls.obj("cdns")
        val server = hls.text("default_cdn")?.let { servers[it] as? JsonObject } ?: servers.values.firstOrNull { it is JsonObject } as? JsonObject
        // The first of the two holds only what every phone can show.
        val address = (server?.text("avc_url") ?: server?.text("url"))?.takeIf { it.startsWith("https://") }
        if (!open || address == null) throw VimeoOnly(title, by)

        return StreamInfo(ServiceList.YouTube.serviceId, link.page, link.page, StreamType.VIDEO_STREAM, link.videoId, title, 0).apply {
            uploaderName = by
            // Blank unless told otherwise, which would look like a channel to open and follow.
            uploaderUrl = (video.obj("owner")["id"] as? JsonPrimitive)?.longOrNull?.let(VimeoCreators::pageOf)
            uploaderAvatars = images(video.obj("owner").text("img_2x") ?: video.obj("owner").text("img"), 60)
            thumbnails = images(video.text("thumbnail_url"), 720)
            duration = (video["duration"] as? JsonPrimitive)?.longOrNull ?: 0
            viewCount = -1
            likeCount = -1
            hlsUrl = address
            previewFrames = listOfNotNull(seekPictures(request.obj("thumb_preview"), duration))
            subtitles = (request["text_tracks"] as? JsonArray).orEmpty().mapNotNull { track ->
                val o = track as? JsonObject ?: return@mapNotNull null
                val url = o.text("url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
                val language = o.text("lang") ?: return@mapNotNull null
                runCatching {
                    SubtitlesStream.Builder().setContent(url, true).setMediaFormat(MediaFormat.VTT)
                        .setLanguageCode(language.substringBefore("-x-")).setAutoGenerated("autogen" in language).build()
                }.getOrNull()
            }
        }
    }

    /** One image with a picture for every so many seconds, laid out in rows. */
    private fun seekPictures(sheet: JsonObject, seconds: Long): Frameset? {
        fun number(name: String) = (sheet[name] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }
        val url = sheet.text("url")?.takeIf { it.startsWith("https://") } ?: return null
        val width = number("frame_width") ?: return null
        val height = number("frame_height") ?: return null
        val count = number("frames") ?: return null
        val columns = number("columns") ?: return null
        val every = (seconds * 1000 / count).toInt().takeIf { it > 0 } ?: return null
        return Frameset(listOf(url), width, height, count, every, columns, (count + columns - 1) / columns)
    }

    private val start = Regex("""playerConfig\s*=\s*(?=\{)""")

    /** The settings are followed by more script, so they end where their first bracket closes. */
    private fun config(page: String): JsonObject? {
        val from = start.find(page)?.range?.last?.plus(1) ?: return null
        var depth = 0
        var quoted = false
        var i = from
        while (i < page.length) {
            when (page[i]) {
                '\\' -> if (quoted) i++
                '"' -> quoted = !quoted
                '{' -> if (!quoted) depth++
                '}' -> if (!quoted && --depth == 0) {
                    return runCatching { json.parseToJsonElement(page.substring(from, i + 1)) as? JsonObject }.getOrNull()
                }
            }
            i++
        }
        return null
    }

    private fun images(url: String?, height: Int) =
        url?.takeIf { it.startsWith("https://") }?.let { listOf(Image(it, height, Image.WIDTH_UNKNOWN, Image.ResolutionLevel.UNKNOWN)) }.orEmpty()

    private fun JsonObject.obj(name: String) = this[name] as? JsonObject ?: JsonObject(emptyMap())
    private fun JsonObject.text(name: String) = (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    /** Whether there is something real under [name]. */
    private fun JsonObject.has(name: String): Boolean = when (val value = this[name]) {
        null, JsonNull -> false
        is JsonPrimitive -> value.contentOrNull !in listOf("", "0", "false")
        is JsonObject -> value.isNotEmpty()
        is JsonArray -> value.isNotEmpty()
    }
}
