package io.github.shoalapps.swordfish.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class Paged<T>(val items: List<T>, val next: Page?, val total: Int? = null)

/** The extractor cannot distinguish disabled comments from Restricted Mode. */
class CommentsUnavailableException : Exception("Comments may be turned off or hidden by Restricted Mode.")

class YouTubeRepo : ChannelSource {
    private val yt = ServiceList.YouTube

    private fun Page?.orNull(): Page? = if (Page.isValid(this)) this else null

    suspend fun trending(): List<VideoItem> = withContext(Dispatchers.IO) {
        val extractor = yt.kioskList.defaultKioskExtractor
        extractor.fetchPage()
        extractor.initialPage.items.filterIsInstance<StreamInfoItem>().map { it.toVideo() }
    }

    /** [filter] is "", "videos" or "channels". [options] narrow it further, to videos only. */
    suspend fun search(query: String, page: Page? = null, filter: String = "", options: SearchOptions = SearchOptions()): Paged<Entry> =
        if (page == null) searches.orElse(listOf(query, filter, options)) { find(query, null, filter, options) } else find(query, page, filter, options)

    private suspend fun find(query: String, page: Page?, filter: String, options: SearchOptions): Paged<Entry> = withContext(Dispatchers.IO) {
        if (page == null && options.active) {
            val (found, next) = FilteredSearch.firstPage(yt, query, options)
            return@withContext Paged(found.mapNotNull { it.toEntry() }, next.orNull())
        }
        val handler = yt.searchQHFactory.fromQuery(query, if (filter.isBlank()) emptyList() else listOf(filter), "")
        if (page == null) {
            val info = SearchInfo.getInfo(yt, handler)
            Paged(info.relatedItems.mapNotNull { it.toEntry() }, info.nextPage.orNull())
        } else {
            val more = SearchInfo.getMoreItems(yt, handler, page)
            Paged(more.items.mapNotNull { it.toEntry() }, more.nextPage.orNull())
        }
    }

    suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        runCatching { yt.suggestionExtractor.suggestionList(query) }.getOrDefault(emptyList())
    }

    /** Recently fetched video details, so opening a video again is instant. Stream links last a few hours. */
    private val streamCache = recent<StreamInfo>(60)
    /** Videos looked up only far enough to play, each with what YouTube has said about it so far. */
    private val readyCache = recent<Pair<StreamInfo, VideoLookup>>(12)

    private fun <T> recent(most: Int) = object : LinkedHashMap<String, Pair<Long, T>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, T>>?) = size > most
    }

    private fun <T> LinkedHashMap<String, Pair<Long, T>>.fresh(id: String): T? =
        synchronized(this) { this[id]?.takeIf { System.currentTimeMillis() - it.first < 2 * 3600_000L }?.second }

    private fun <T> LinkedHashMap<String, Pair<Long, T>>.keep(id: String, what: T) =
        synchronized(this) { this[id] = System.currentTimeMillis() to what }

    @Volatile private var blockedUntil = 0L

    /** A lookup that's under way. The second half is only started when someone wants it. */
    private class Going(val streams: Deferred<StreamInfo>, val everything: Deferred<StreamInfo>)
    private val lookups = HashMap<Pair<String, Boolean>, Going>()

    /**
     * A video's details and streams. [insist] is for a video someone is waiting for: if YouTube wants
     * proof that this isn't a bot, two other YouTube apps are tried before giving up.
     */
    suspend fun stream(url: String, insist: Boolean = false): StreamInfo {
        val id = videoIdOf(url)
        return streamCache.fresh(id) ?: going(id, url, insist).everything.await()
    }

    /**
     * The same, as soon as there's enough to play it. [isPartial] says whether the description, likes
     * and suggestions are still to come from [stream], which this has already set going.
     */
    suspend fun start(url: String, insist: Boolean = false): StreamInfo {
        val id = videoIdOf(url)
        if (SiteLink.of(url) != null) return stream(url, insist)
        // What was fetched ahead of a tap belongs to these exact links, so they come first.
        readyCache.fresh(id)?.let { return it.first }
        streamCache.fresh(id)?.let { return it }
        val going = going(id, url, insist)
        going.everything.start()
        return try { going.streams.await() } catch (e: CancellationException) { throw e } catch (_: Exception) { going.everything.await() }
    }

    /** True for a video that's only been looked up far enough to play. */
    fun isPartial(info: StreamInfo): Boolean = info in partial
    private val partial = java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(java.util.WeakHashMap<StreamInfo, Boolean>()))

    private fun going(id: String, url: String, insist: Boolean): Going = synchronized(lookups) {
        // Tapping a video that's already being looked up ahead of time waits for that, not a second go.
        lookups.getOrPut(id to insist) {
            val scope = io.github.shoalapps.swordfish.AppGraph.scope
            val lookup = readyCache.fresh(id)?.second ?: VideoLookup(id)
            val elsewhere = SiteLink.of(url)
            val streams = scope.async(Dispatchers.IO, CoroutineStart.LAZY) {
                lookup.streams().also { partial += it; readyCache.keep(id, it to lookup) }
            }
            val everything = scope.async(Dispatchers.IO, CoroutineStart.LAZY) {
                if (elsewhere != null) lookUpElsewhere(elsewhere) else lookUp(id, lookup, insist)
            }
            Going(streams, everything).also { going ->
                // Kept until it has all been found out, or until half has and nobody asked for the rest.
                everything.invokeOnCompletion { finished(id to insist, going) }
                streams.invokeOnCompletion { if (!everything.isActive) finished(id to insist, going) }
            }
        }
    }

    private fun finished(key: Pair<String, Boolean>, going: Going) {
        synchronized(lookups) { if (lookups[key] === going) lookups.remove(key) }
    }

    private val http get() = io.github.shoalapps.swordfish.AppGraph.http

    /** What else the person behind a Vimeo video has made, which stands in for suggestions. */
    suspend fun moreFrom(video: VideoItem): List<VideoItem> =
        video.channelUrl?.takeIf(VimeoCreators::has)?.let { VimeoCreators.videos(http, it).videos }.orEmpty().filterNot { it.id == video.id }

    private suspend fun lookUpElsewhere(link: SiteLink): StreamInfo {
        if (link.site != OtherSite.VIMEO) throw VimeoOnly()
        return Vimeo.stream(io.github.shoalapps.swordfish.AppGraph.http, link).also { streamCache.keep(link.videoId, it) }
    }

    private suspend fun lookUp(id: String, lookup: VideoLookup, insist: Boolean): StreamInfo = withContext(Dispatchers.IO) {
        val info = try {
            lookup.everything { work -> io.github.shoalapps.swordfish.AppGraph.scope.launch { work() } }
        } catch (e: Exception) {
            VideoLookup.Visitors.forget()
            val http = io.github.shoalapps.swordfish.AppGraph.http
            when {
                // Made-for-kids videos: YouTube still serves them to its Kids app.
                KidsClient.shouldTry(e) -> runCatching { KidsClient.stream(http, id) }.getOrElse { throw e }
                // Once every way has been refused, asking again for each video would only prolong a block.
                insist && System.currentTimeMillis() > blockedUntil && io.github.shoalapps.swordfish.player.NetworkInfo.isBotCheck(e) ->
                    runCatching { KidsClient.streamWhenBlocked(http, id) }
                        .getOrElse { blockedUntil = System.currentTimeMillis() + 10 * 60_000L; throw e }
                else -> throw e
            }
        }
        streamCache.keep(id, info)
        lookup.finished()
        info
    }

    /** Drops cached details, e.g. after YouTube rejected one of its stream links. */
    fun forget(url: String) {
        synchronized(streamCache) { streamCache.remove(videoIdOf(url)) }
        synchronized(readyCache) { readyCache.remove(videoIdOf(url)) }
        VideoLookup.Visitors.forget()
    }

    /**
     * Finds the streams of a video that may be tapped soon. That's one request, where the whole page
     * takes three; the rest is asked for once it's really opened. Null if it can't be played.
     */
    suspend fun ready(id: String): StreamInfo? {
        if (!NetworkPolicy.backgroundAllowed()) return null
        readyCache.fresh(id)?.let { return it.first }
        streamCache.fresh(id)?.let { return it }
        return try { going(id, "https://www.youtube.com/watch?v=$id", false).streams.await() }
        catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }

    /** Channel pictures looked up for videos that arrived without one (chart and search results). */
    private val avatarCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val avatarGate = Semaphore(3)

    /** A channel's picture, fetched once per session; null if it can't be found. */
    suspend fun channelAvatar(channelUrl: String): String? {
        if (VimeoCreators.has(channelUrl)) return null
        avatarCache[channelUrl]?.let { return it.ifEmpty { null } }
        if (NetworkPolicy.savingData()) return null
        return avatarGate.withPermit {
            avatarCache[channelUrl]?.let { return@withPermit it.ifEmpty { null } }
            val url = runCatching {
                withContext(Dispatchers.IO) { ChannelInfo.getInfo(yt, channelUrl).avatars.smallUrl() }
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
            avatarCache[channelUrl] = url.orEmpty()
            url
        }
    }

    /** Pages opened in the last ten minutes, so going back to one shows it at once. */
    private val channels = Recent<ChannelDetails>(20, 10 * 60_000L)
    private val firstPages = Recent<ChannelPage>(30, 10 * 60_000L)
    private val searches = Recent<Paged<Entry>>(20, 10 * 60_000L)

    override suspend fun channel(url: String): ChannelDetails = channels.orElse(url) { lookUpChannel(url) }

    private suspend fun lookUpChannel(url: String): ChannelDetails = withContext(Dispatchers.IO) {
        if (VimeoCreators.nameIn(url) != null) return@withContext VimeoCreators.channel(http, url)
        val info = ChannelInfo.getInfo(yt, url)
        ChannelDetails(
            url = info.url,
            name = info.name ?: "",
            avatar = info.avatars.bestUrl(),
            banner = info.banners.bestUrl(),
            subscribers = info.subscriberCount,
            description = info.description,
            tabs = ChannelTab.of(info.tabs),
        )
    }

    override suspend fun channelTab(channel: ChannelDetails, tab: ChannelTab, page: Page?): ChannelPage =
        if (page == null) firstPages.orElse(channel.url to tab) { lookUpTab(channel, tab, null) } else lookUpTab(channel, tab, page)

    private suspend fun lookUpTab(channel: ChannelDetails, tab: ChannelTab, page: Page?): ChannelPage = withContext(Dispatchers.IO) {
        val handler = channel.tabs[tab] ?: return@withContext ChannelPage()
        if (VimeoCreators.has(channel.url)) return@withContext VimeoCreators.videos(http, channel.url, page)
        val items: List<InfoItem>
        val next: Page?
        if (page == null) {
            val info = ChannelTabInfo.getInfo(yt, handler)
            items = info.relatedItems
            next = info.nextPage
        } else {
            val more = ChannelTabInfo.getMoreItems(yt, handler, page)
            items = more.items
            next = more.nextPage
        }
        ChannelPage(
            videos = items.filterIsInstance<StreamInfoItem>().map {
                if (tab == ChannelTab.SHORTS) it.toShort(channel.name, channel.url, channel.avatar) else it.toVideo()
            },
            playlists = items.filterIsInstance<PlaylistInfoItem>().mapNotNull { it.toPlaylist() },
            next = next.orNull(),
        )
    }

    override suspend fun channelSearch(channel: ChannelDetails, query: String, page: Page?): ChannelPage = withContext(Dispatchers.IO) {
        val id = channelIdOf(channel.url) ?: throw IllegalStateException("No id for this channel")
        val (found, next) = ChannelSearch.page(yt, id, query, page)
        ChannelPage(
            videos = found.filterIsInstance<StreamInfoItem>().map { it.toVideo() }.map { v ->
                // Results on a channel's page don't always repeat whose they are.
                if (v.channelName.isBlank()) v.copy(channelName = channel.name, channelUrl = channel.url, channelAvatar = channel.avatar) else v
            },
            next = next,
        )
    }

    override suspend fun publicPlaylist(id: String, page: Page?): PlaylistPage = withContext(Dispatchers.IO) {
        val url = "https://www.youtube.com/playlist?list=$id"
        if (page == null) {
            val info = PlaylistInfo.getInfo(yt, url)
            PlaylistPage(info.name.orEmpty(), info.uploaderName.orEmpty(), info.streamCount, info.relatedItems.map { it.toVideo() }, info.nextPage.orNull())
        } else {
            val more = PlaylistInfo.getMoreItems(yt, url, page)
            PlaylistPage("", "", -1, more.items.map { it.toVideo() }, more.nextPage.orNull())
        }
    }

    private fun StreamInfoItem.toShort(channelName: String, channelUrl: String, avatar: String?) = toVideo().copy(
        isShort = true,
        url = "https://www.youtube.com/shorts/${videoIdOf(url)}",
        channelName = uploaderName?.takeIf { it.isNotBlank() } ?: channelName,
        channelUrl = channelUrl,
        channelAvatar = avatar,
    )

    /** Latest uploads from every subscription, using YouTube's lightweight RSS feeds. */
    suspend fun feed(subs: List<Sub>): List<VideoItem> = coroutineScope {
        val gate = Semaphore(10)
        subs.map { sub ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    runCatching {
                        if (VimeoCreators.has(sub.url)) return@runCatching VimeoCreators.videos(http, sub.url).videos.map { it.copy(channelUrl = sub.url) }
                        val extractor = yt.getFeedExtractor(sub.url) ?: return@runCatching emptyList<VideoItem>()
                        extractor.fetchPage()
                        extractor.initialPage.items.filterIsInstance<StreamInfoItem>().map {
                            // Channel RSS feeds link Shorts as /shorts/ID; nothing else marks them.
                            it.toVideo().let { v -> v.copy(channelUrl = sub.url, channelAvatar = sub.avatar, isShort = v.isShort || v.url.contains("/shorts/")) }
                        }
                    }.getOrDefault(emptyList())
                }
            }
        }.awaitAll()
            .flatten()
            .sortedByDescending { it.uploadedEpoch ?: 0L }
    }

    suspend fun comments(url: String, page: Page? = null): Paged<Comment> = withContext(Dispatchers.IO) {
        if (page == null) {
            val info = CommentsInfo.getInfo(yt, url)
            if (info.isCommentsDisabled) throw CommentsUnavailableException()
            Paged(info.relatedItems.filterIsInstance<CommentsInfoItem>().map { it.toComment() }, info.nextPage.orNull(), info.commentsCount.takeIf { it >= 0 })
        } else {
            val more = CommentsInfo.getMoreItems(yt, url, page)
            Paged(more.items.filterIsInstance<CommentsInfoItem>().map { it.toComment() }, more.nextPage.orNull())
        }
    }

    suspend fun replies(url: String, page: Page): Paged<Comment> = withContext(Dispatchers.IO) {
        val more = CommentsInfo.getMoreItems(yt, url, page)
        Paged(more.items.filterIsInstance<CommentsInfoItem>().map { it.toComment() }, more.nextPage.orNull())
    }

    private fun CommentsInfoItem.toComment() = Comment(
        id = commentId ?: "",
        repliesPage = replies?.takeIf { Page.isValid(it) },
        // YouTube leaves some names out; the address still has the handle.
        author = uploaderName?.takeIf { it.isNotBlank() } ?: uploaderUrl.orEmpty().substringAfterLast('/').takeIf { it.startsWith("@") }.orEmpty(),
        avatar = uploaderAvatars.smallUrl(),
        html = commentText?.content ?: "",
        likes = likeCount,
        date = textualUploadDate,
        replies = replyCount,
        pinned = isPinned,
        hearted = isHeartedByUploader,
    )

    /** One of YouTube's remaining charts: trending_music, trending_gaming, trending_podcasts_episodes, trending_movies_and_shows, live. */
    suspend fun kiosk(id: String): List<VideoItem> = withContext(Dispatchers.IO) {
        val extractor = yt.kioskList.getExtractorById(id, null)
        extractor.fetchPage()
        extractor.initialPage.items.filterIsInstance<StreamInfoItem>().map { it.toVideo() }
    }

    /**
     * What YouTube suggests alongside each of these videos: the nearest thing to its Home page
     * without an account. One list per video; ones that fail are left out.
     */
    suspend fun suggestedFrom(videos: List<VideoItem>): List<List<VideoItem>> = coroutineScope {
        val gate = Semaphore(3)
        videos.map { v ->
            async {
                gate.withPermit {
                    try {
                        stream(v.url).relatedItems.filterIsInstance<StreamInfoItem>().map { it.toVideo() }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }
        }.awaitAll().filter { it.isNotEmpty() }
    }

    /**
     * Signed-out Home. YouTube removed its Trending page, so this mixes the charts that
     * are left with your subscriptions, a few live streams at most.
     */
    suspend fun discoverFeed(subs: List<Sub>): List<VideoItem> = coroutineScope {
        val charts = listOf("trending_music", "trending_gaming", "trending_podcasts_episodes", "trending_movies_and_shows")
            .map { id -> async { runCatching { kiosk(id) }.getOrDefault(emptyList()) } }
        val live = async { runCatching { kiosk("live") }.getOrDefault(emptyList()).take(4) }
        val subFeed = async { if (subs.isEmpty()) emptyList() else runCatching { feed(subs).take(60) }.getOrDefault(emptyList()) }
        val lists = listOf(subFeed.await()) + charts.awaitAll().map { it.shuffled() } + listOf(live.await())
        val out = mutableListOf<VideoItem>()
        val max = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until max) lists.forEach { l -> l.getOrNull(i)?.let(out::add) }
        out.distinctBy { it.id }
    }

    /** Shorts from a channel's Shorts tab. */
    suspend fun channelShorts(url: String): List<VideoItem> = withContext(Dispatchers.IO) {
        val info = ChannelInfo.getInfo(yt, url)
        val tab = info.tabs.firstOrNull { ChannelTabs.SHORTS in it.contentFilters } ?: return@withContext emptyList()
        ChannelTabInfo.getInfo(yt, tab).relatedItems.filterIsInstance<StreamInfoItem>()
            .map { it.toShort(info.name.orEmpty(), info.url, info.avatars.smallUrl()) }
    }

    /**
     * Shorts for people who aren't signed in: the Shorts tabs of channels you follow,
     * topped up with some popular channels.
     */
    suspend fun shorts(subs: List<Sub> = emptyList()): List<VideoItem> = coroutineScope {
        val popular = listOf(
            "UCX6OQ3DkcsbYNE6H8uQQuVA", "UCY1kMZp36IQSyNx_9h4mpCg", "UCHnyfMqiRRG1u-2MsSQLbXA",
            "UCsXVk37bltHxD1rDPwtNM8Q", "UCRijo3ddMTht_IHyNSNXpNQ", "UCBJycsmduvYEL83R_U4JriQ",
            "UCXuqSBlHAE6Xw-yeJA0Tunw", "UC6107grRI4m0o2-emgoDnAA", "UCwmZiChSryoWQCZMIQezgTg",
            "UCLA_DiR1FfKNvjuUpBHmylQ",
        ).map { channelUrlOf(it) }
        val urls = (subs.map { it.url }.filterNot(VimeoCreators::has).shuffled().take(8) + popular.shuffled()).distinct().take(10)
        val gate = Semaphore(5)
        urls.map { u -> async { gate.withPermit { runCatching { channelShorts(u).take(8) }.getOrDefault(emptyList()) } } }
            .awaitAll()
            .let { lists ->
                val out = mutableListOf<VideoItem>()
                val max = lists.maxOfOrNull { it.size } ?: 0
                for (i in 0 until max) lists.shuffled().forEach { l -> l.getOrNull(i)?.let(out::add) }
                out.distinctBy { it.id }
            }
    }

    /** Educational feed: searches each chosen topic and interleaves the results. */
    suspend fun learningFeed(topicKeys: Set<String>, shuffleSeed: Int = 0): List<VideoItem> = coroutineScope {
        val topics = topicKeys.mapNotNull { LearningTopics.of(it) }.ifEmpty { LearningTopics.all.take(4) }
        val lists = topics.map { t ->
            async {
                val q = t.queries[(shuffleSeed + t.key.length) % t.queries.size]
                runCatching { search(q).items }.getOrDefault(emptyList())
                    .filterIsInstance<Entry.Video>()
                    .map { it.item }
                    .filter { !it.isShort && (it.durationSec < 0 || it.durationSec >= 180) }
            }
        }.awaitAll()
        val out = mutableListOf<VideoItem>()
        val max = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until max) lists.forEach { l -> l.getOrNull(i)?.let(out::add) }
        out.distinctBy { it.id }
    }

    suspend fun topicFeed(key: String): List<VideoItem> {
        val t = LearningTopics.of(key) ?: return emptyList()
        return search(t.queries.first()).items.filterIsInstance<Entry.Video>().map { it.item }.filter { !it.isShort }
    }
}
