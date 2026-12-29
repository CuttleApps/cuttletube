package io.github.shoalapps.swordfish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import java.time.LocalDateTime
import java.time.ZoneId

/** A Vimeo video as Vimeo tells anyone about it. [description] is HTML. */
data class VimeoDetails(val video: VideoItem, val description: String, val likes: Long)

/**
 * The people behind Vimeo's videos, and what Vimeo says about their videos without a key. It lists a person's
 * latest 60 videos. Comments, likes of your own and search all need a key that an app can't keep secret.
 */
object VimeoCreators {
    private const val API = "https://vimeo.com/api/v2/"
    private const val PER_PAGE = 20
    private const val PAGES = 3

    /** The address the app keeps for somebody. Their name in links can change, and this can't. */
    fun pageOf(id: Long) = "https://vimeo.com/user$id"

    private val kept = Regex("""https://vimeo\.com/user(\d{1,12})""")
    fun has(url: String?) = url != null && kept.matches(url)

    private val link = Regex("""https?://(?:www\.)?vimeo\.com/([A-Za-z][A-Za-z0-9_]{1,49})(?:/videos)?/?(?:[?#].*)?""")
    /** Pages of Vimeo's own that look like somebody's name. */
    private val notPeople = setOf(
        "about", "album", "api", "apps", "awards", "blog", "careers", "categories", "channels", "contact", "cookie_policy", "create", "customers",
        "dmca", "docs", "enterprise", "event", "events", "explore", "features", "for", "groups", "help", "home", "integrations", "investors", "jobs", "join",
        "legal", "library", "live", "log_in", "login", "manage", "marketplace", "ondemand", "ott", "partners", "plans", "press", "pricing", "privacy",
        "product", "search", "settings", "showcase", "site_map", "solutions", "stock", "store", "stats", "tag", "terms", "upgrade", "upload", "video", "videos",
        "watch", "watchlater",
    )

    /** The name of the person a link is to, or null when it's to something else. */
    fun nameIn(url: String): String? = link.matchEntire(url.trim())?.groupValues?.get(1)?.takeIf { it.lowercase() !in notPeople }

    suspend fun details(http: OkHttpClient, video: SiteLink): VimeoDetails? =
        // One that's only for people with the link isn't told about.
        if (video.key != null) null else readDetails(ask(http, "video/${video.id}.json"))

    suspend fun channel(http: OkHttpClient, url: String): ChannelDetails =
        nameIn(url)?.let { readChannel(ask(http, "$it/info.json")) } ?: throw unreachable()

    /** [page] is null for the first. */
    suspend fun videos(http: OkHttpClient, url: String, page: Page? = null): ChannelPage {
        val number = page?.url?.toIntOrNull() ?: 1
        val name = nameIn(url) ?: throw unreachable()
        return readVideos(ask(http, "$name/videos.json?page=$number") ?: throw unreachable(), number)
    }

    /** Films that Vimeo's own staff chose, newest first. */
    suspend fun staffPicks(http: OkHttpClient, page: Int): ChannelPage =
        readVideos(ask(http, "channel/staffpicks/videos.json?page=$page") ?: throw unreachable(), page)

    /** All of the staff's choices that Vimeo lists, or just the first of its [pages]. Empty when it doesn't answer. */
    suspend fun allStaffPicks(http: OkHttpClient, pages: Int = PAGES): List<VideoItem> = coroutineScope {
        (1..pages).map { async { runCatching { staffPicks(http, it).videos }.getOrDefault(emptyList()) } }.awaitAll().flatten().distinctBy { it.id }
    }

    private fun unreachable() = IllegalStateException("Couldn't reach Vimeo. Try again.")

    private suspend fun ask(http: OkHttpClient, what: String): String? = runInterruptible(Dispatchers.IO) {
        // Interrupted when nobody is waiting for it any more.
        try {
            http.newCall(Request.Builder().url(API + what).build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
        } catch (_: java.io.IOException) {
            null
        }
    }

    fun readDetails(answer: String?): VimeoDetails? {
        val o = (parse(answer) as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        return VimeoDetails(video(o) ?: return null, o.text("description").orEmpty(), o.number("stats_number_of_likes") ?: -1)
    }

    fun readChannel(answer: String?): ChannelDetails? {
        val o = parse(answer) as? JsonObject ?: return null
        val url = pageOf(o.number("id") ?: return null)
        return ChannelDetails(
            url = url, name = o.text("display_name").orEmpty(), avatar = o.picture("portrait_huge"), banner = null, subscribers = -1,
            description = o.text("bio")?.replace(Regex("""<br\s*/?>"""), ""),
            tabs = mapOf(ChannelTab.VIDEOS to ListLinkHandler(url, url, url.substringAfterLast('/'), listOf(ChannelTab.VIDEOS.filter), "")),
        )
    }

    fun readVideos(answer: String, page: Int): ChannelPage {
        val all = (parse(answer) as? JsonArray ?: throw unreachable()).filterIsInstance<JsonObject>()
        // Those that play only on Vimeo's own site, or on sites their owner chose, are of no use here.
        return ChannelPage(
            videos = all.filter { it.text("embed_privacy") in listOf(null, "anywhere") }.mapNotNull(::video),
            next = if (all.size >= PER_PAGE && page < PAGES) Page("${page + 1}") else null,
        )
    }

    private fun video(o: JsonObject): VideoItem? {
        val link = SiteLink(OtherSite.VIMEO, o.number("id")?.toString() ?: return null)
        val at = o.text("upload_date")?.let(::uploaded)
        return VideoItem(
            url = link.page, id = link.videoId, title = o.text("title").orEmpty(), channelName = o.text("user_name").orEmpty(),
            channelUrl = o.number("user_id")?.let(::pageOf), channelAvatar = o.picture("user_portrait_large"), thumbnail = o.picture("thumbnail_large"),
            durationSec = o.number("duration") ?: -1, views = o.number("stats_number_of_plays") ?: -1, uploaded = at, uploadedEpoch = parseIsoEpoch(at),
        )
    }

    /** Vimeo writes the time in New York, without saying so. */
    private fun uploaded(text: String): String? = runCatching {
        LocalDateTime.parse(text.replace(' ', 'T')).atZone(ZoneId.of("America/New_York")).toInstant().toString()
    }.getOrNull()

    private fun parse(answer: String?) = answer?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() }
    private fun JsonObject.text(name: String) = (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    private fun JsonObject.number(name: String) = (this[name] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.picture(name: String) = text(name)?.takeIf { it.startsWith("https://") }
}
