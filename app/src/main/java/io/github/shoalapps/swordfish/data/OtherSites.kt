package io.github.shoalapps.swordfish.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Video sites other than YouTube. Their videos play in the player each site offers for other apps and pages, except for [Vimeo]'s open ones. */
enum class OtherSite(val label: String, /** Off while the site's player stays black in the app. */ val offered: Boolean) {
    DAILYMOTION("Dailymotion", false), VIMEO("Vimeo", true), BILIBILI("Bilibili", false)
}

/** A video on another site. [key] is the second part of an unlisted Vimeo link, which its owner shares with it. */
data class SiteLink(val site: OtherSite, val id: String, val key: String? = null) {
    val page: String get() = when (site) {
        OtherSite.DAILYMOTION -> "https://www.dailymotion.com/video/$id"
        OtherSite.VIMEO -> "https://vimeo.com/$id" + key?.let { "/$it" }.orEmpty()
        OtherSite.BILIBILI -> "https://www.bilibili.com/video/$id"
    }

    /** What the app's own lists and player call this video. Never the shape of a YouTube id. */
    val videoId: String get() = "${site.name.lowercase()}-$id"

    val player: String get() = when (site) {
        OtherSite.DAILYMOTION -> "https://geo.dailymotion.com/player.html?video=$id"
        OtherSite.VIMEO -> "https://player.vimeo.com/video/$id?dnt=1" + key?.let { "&h=$it" }.orEmpty()
        OtherSite.BILIBILI -> "https://player.bilibili.com/player.html?isOutside=true&bvid=$id&autoplay=0"
    }

    /**
     * The page that holds [player], the way each site asks for it: in a frame, on a page that says which site it is
     * from. Dailymotion plays nothing without that.
     */
    val embed: String get() = """
        <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width, initial-scale=1">
        <style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{border:0;width:100%;height:100%;display:block}</style></head>
        <body><iframe src="${player.replace("&", "&amp;")}" referrerpolicy="strict-origin-when-cross-origin"
        allow="autoplay; fullscreen; encrypted-media; picture-in-picture" allowfullscreen></iframe></body></html>
    """.trimIndent()

    companion object {
        private val dailymotionId = Regex("[A-Za-z0-9]{5,24}")
        private val vimeoId = Regex("[0-9]{5,12}")
        private val vimeoKey = Regex("[0-9a-f]{6,20}")
        private val bilibiliId = Regex("BV[0-9A-Za-z]{10}")

        fun of(url: String): SiteLink? {
            val link = url.toHttpUrlOrNull() ?: return null
            val path = link.pathSegments.filter { it.isNotEmpty() }
            fun after(name: String) = path.getOrNull(path.indexOf(name) + 1)?.takeIf { name in path }
            return when {
                // The words after the id in older links are only for show.
                link.on("dailymotion.com") -> (after("video") ?: link.queryParameter("video"))?.substringBefore('_')
                    ?.takeIf(dailymotionId::matches)?.let { SiteLink(OtherSite.DAILYMOTION, it) }
                link.on("dai.ly") -> path.firstOrNull()?.takeIf(dailymotionId::matches)?.let { SiteLink(OtherSite.DAILYMOTION, it) }
                // Numbers elsewhere in a Vimeo address stand for albums, events and videos on sale.
                link.on("vimeo.com") -> (after("video") ?: after("videos") ?: path.getOrNull(if (path.firstOrNull() == "channels") 2 else 0))
                    ?.takeIf(vimeoId::matches)?.let { id ->
                        val key = path.getOrNull(path.indexOf(id) + 1) ?: link.queryParameter("h")
                        SiteLink(OtherSite.VIMEO, id, key?.takeIf(vimeoKey::matches))
                    }
                link.on("bilibili.com") -> (after("video") ?: link.queryParameter("bvid"))
                    ?.takeIf(bilibiliId::matches)?.let { SiteLink(OtherSite.BILIBILI, it) }
                else -> null
            }
        }

        /** Bilibili's own app shares short links that don't say which video they are for. */
        fun isShortened(url: String) = url.toHttpUrlOrNull()?.on("b23.tv") == true

        private fun HttpUrl.on(name: String) = host == name || host.endsWith(".$name")
    }
}

data class SiteVideo(val link: SiteLink, val title: String, val by: String, val thumbnail: String?, val durationSec: Long)

data class SitePage(val videos: List<SiteVideo>, val more: Boolean)

/** Looks videos up on the other sites. Only Dailymotion can be searched without a key. */
class OtherSites(private val http: OkHttpClient) {
    suspend fun search(query: String, page: Int): SitePage = withContext(Dispatchers.IO) {
        val url = "https://api.dailymotion.com/videos".toHttpUrl().newBuilder()
            .addQueryParameter("search", query)
            .addQueryParameter("sort", "relevance")
            .addQueryParameter("family_filter", "true")
            .addQueryParameter("fields", "id,title,duration,owner.screenname,thumbnail_360_url,allow_embed,private")
            .addQueryParameter("limit", "30")
            .addQueryParameter("page", page.toString())
            .build()
        http.newCall(Request.Builder().url(url).build()).execute().use { answer ->
            if (!answer.isSuccessful) throw java.io.IOException("Dailymotion answered ${answer.code}")
            readSearch(answer.body?.string().orEmpty())
        }
    }

    /** Follows a short link to the video it stands for. */
    suspend fun expand(url: String): SiteLink? = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { SiteLink.of(it.request.url.toString()) }
        }.getOrNull()
    }

    companion object {
        /** Leaves out private videos, and those whose owners don't let other apps play them. */
        fun readSearch(text: String): SitePage {
            val root = json.parseToJsonElement(text) as? JsonObject ?: return SitePage(emptyList(), false)
            fun JsonObject.value(name: String) = this[name] as? JsonPrimitive
            val videos = (root["list"] as? JsonArray).orEmpty().mapNotNull { entry ->
                val video = entry as? JsonObject ?: return@mapNotNull null
                if (video.value("allow_embed")?.booleanOrNull != true || video.value("private")?.booleanOrNull == true) return@mapNotNull null
                val link = SiteLink.of("https://dai.ly/" + video.value("id")?.contentOrNull) ?: return@mapNotNull null
                SiteVideo(
                    link, video.value("title")?.contentOrNull.orEmpty(), video.value("owner.screenname")?.contentOrNull.orEmpty(),
                    video.value("thumbnail_360_url")?.contentOrNull?.takeIf { it.startsWith("https://") },
                    video.value("duration")?.longOrNull ?: -1,
                )
            }
            return SitePage(videos, root.value("has_more")?.booleanOrNull == true)
        }
    }
}
