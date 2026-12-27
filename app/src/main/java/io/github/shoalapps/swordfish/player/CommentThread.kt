package io.github.shoalapps.swordfish.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.Comment
import io.github.shoalapps.swordfish.data.Paged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

/** One video's comments and their replies, a page at a time. The watch page and Shorts each hold one. */
class CommentThread(
    private val scope: CoroutineScope,
    private val fetch: suspend (url: String, page: Page?) -> Paged<Comment> = { url, page -> AppGraph.repo.comments(url, page) },
    private val fetchReplies: suspend (url: String, page: Page) -> Paged<Comment> = { url, page -> AppGraph.repo.replies(url, page) },
) {
    var videoId by mutableStateOf<String?>(null)
        private set
    var comments by mutableStateOf<List<Comment>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** How many comments YouTube says the video has, once known. */
    var count by mutableStateOf<Int?>(null)
        private set
    val hasMore get() = next != null

    private var url: String? = null
    private var next by mutableStateOf<Page?>(null)
    private var job: Job? = null
    /** Changes with the video, so an answer about the last one is dropped. */
    private var generation = 0

    private val replies = mutableStateMapOf<String, List<Comment>>()
    private val openReplies = mutableStateMapOf<String, Boolean>()
    private val loadingReplies = mutableStateMapOf<String, Boolean>()
    private val failedReplies = mutableStateMapOf<String, Boolean>()
    /** The page after the replies already here. A comment without an entry hasn't been asked about yet. */
    private val nextReplies = mutableStateMapOf<String, Page?>()

    fun repliesTo(c: Comment): List<Comment> = replies[c.id].orEmpty()
    fun hasReplies(c: Comment) = c.repliesPage != null || replies.containsKey(c.id)
    fun repliesOpen(c: Comment) = openReplies[c.id] == true
    fun repliesLoading(c: Comment) = loadingReplies[c.id] == true
    fun repliesFailed(c: Comment) = failedReplies[c.id] == true
    fun hasMoreReplies(c: Comment) = nextReplies[c.id] != null

    /** Turns to another video. Nothing is fetched until [load]. */
    fun show(videoId: String, url: String) {
        generation++
        job?.cancel()
        this.videoId = videoId
        this.url = url
        comments = emptyList(); next = null; loading = false; error = null; count = null
        replies.clear(); openReplies.clear(); loadingReplies.clear(); failedReplies.clear(); nextReplies.clear()
    }

    /** Fetches the first comments, or the next ones. */
    fun load() {
        val from = url ?: return
        if (loading || (comments.isNotEmpty() && next == null)) return
        val asked = generation
        loading = true
        error = null
        job = scope.launch {
            val result = runCatching { fetch(from, next) }
            if (asked != generation) return@launch
            result
                .onSuccess {
                    comments = (comments + it.items).distinctBy(::key)
                    next = it.next
                    it.total?.let { n -> count = n }
                }
                .onFailure { error = NetworkInfo.friendlyError(it) }
            loading = false
        }
    }

    fun toggleReplies(c: Comment) {
        if (repliesOpen(c)) { openReplies.remove(c.id); return }
        openReplies[c.id] = true
        if (!nextReplies.containsKey(c.id)) loadReplies(c)
    }

    /** Fetches the first replies, or the next ones. */
    fun loadReplies(c: Comment) {
        val from = url ?: return
        val page = (if (nextReplies.containsKey(c.id)) nextReplies[c.id] else c.repliesPage) ?: return
        if (repliesLoading(c)) return
        val asked = generation
        loadingReplies[c.id] = true
        failedReplies.remove(c.id)
        scope.launch {
            val result = runCatching { fetchReplies(from, page) }
            if (asked != generation) return@launch
            result
                .onSuccess {
                    replies[c.id] = (repliesTo(c) + it.items).distinctBy(::key)
                    nextReplies[c.id] = it.next
                }
                .onFailure { failedReplies[c.id] = true }
            loadingReplies.remove(c.id)
        }
    }

    /** Posts a comment (or a reply when [to] is set). Returns an error message or null. */
    suspend fun post(text: String, to: Comment?): String? {
        val id = videoId ?: return "No video"
        val store = AppGraph.store
        if (!store.signedIn) return "Sign in to comment"
        val asked = generation
        return runCatching {
            if (to == null) AppGraph.account.postComment(id, text) else AppGraph.account.replyToComment(id, to.id, text)
        }.fold(
            onSuccess = {
                val mine = Comment(
                    id = "local-${System.currentTimeMillis()}",
                    author = store.account.value?.name ?: AppLanguage.translate("You"),
                    avatar = store.account.value?.avatar,
                    html = text.replace("<", "&lt;"),
                    likes = 0, date = AppLanguage.translate("Waiting to sync"), replies = 0, pinned = false, hearted = false,
                )
                if (asked == generation) {
                    if (to == null) comments = listOf(mine) + comments
                    else { replies[to.id] = repliesTo(to) + mine; openReplies[to.id] = true }
                }
                null
            },
            onFailure = { it.message ?: "Couldn't post" },
        )
    }

    private fun key(c: Comment) = c.id.ifEmpty { c.author + c.html }
}
