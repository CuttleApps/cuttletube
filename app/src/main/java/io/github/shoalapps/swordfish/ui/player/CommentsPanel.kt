@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.swordfish.ui.player

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.Comment
import io.github.shoalapps.swordfish.data.formatCount
import io.github.shoalapps.swordfish.player.CommentRatings
import io.github.shoalapps.swordfish.player.CommentThread
import io.github.shoalapps.swordfish.player.Rating
import io.github.shoalapps.swordfish.ui.components.Avatar
import io.github.shoalapps.swordfish.ui.components.CenterLoading
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.toast
import kotlinx.coroutines.launch

/** A video's comments with their replies, and a box to write your own when signed in. */
@Composable
internal fun CommentsPanel(thread: CommentThread, onLink: (String) -> Unit, modifier: Modifier, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var replyTo by remember { mutableStateOf<Comment?>(null) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val signedIn = AppGraph.store.signedIn
    run {
        Column(modifier.fillMaxWidth().imePadding()) {
            PanelHeader("Comments", onDismiss, thread.count?.let { formatCount(it.toLong()) })
            LazyColumn(Modifier.weight(1f).testTag("comments"), contentPadding = PaddingValues(bottom = 16.dp)) {
                itemsIndexed(thread.comments, key = { i, c -> c.id.ifEmpty { "c$i" } }) { i, c ->
                    CommentRow(c, thread.videoId, onLink, onReply = if (signedIn) ({ replyTo = c }) else null)
                    if (thread.hasReplies(c)) {
                        val open = thread.repliesOpen(c)
                        TextButton(
                            onClick = { thread.toggleReplies(c) },
                            modifier = Modifier.padding(start = 52.dp),
                        ) {
                            Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp))
                            Text(
                                if (open) "Hide replies" else "${c.replies.coerceAtLeast(1)} ${if (c.replies == 1) "reply" else "replies"}",
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                        // Straight down: the default also widens from one corner, which swept replies in sideways.
                        androidx.compose.animation.AnimatedVisibility(
                            open,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(start = 32.dp)) {
                                thread.repliesTo(c).forEach { r ->
                                    CommentRow(r, thread.videoId, onLink, onReply = if (signedIn) ({ replyTo = c }) else null, small = true)
                                }
                            }
                        }
                        if (thread.repliesLoading(c)) {
                            LoadingIndicator(Modifier.padding(start = 60.dp).size(28.dp))
                        } else if (open && (thread.repliesFailed(c) || thread.hasMoreReplies(c))) {
                            TextButton(onClick = { thread.loadReplies(c) }, modifier = Modifier.padding(start = 84.dp)) {
                                Text(if (thread.repliesFailed(c)) "Couldn't load replies. Try again." else "Show more replies")
                            }
                        }
                    }
                    if (i >= thread.comments.size - 4 && thread.hasMore) {
                        LaunchedEffect(i) { thread.load() }
                    }
                }
                if (thread.loading) item { CenterLoading() }
                if (!thread.loading && thread.comments.isEmpty() && thread.error == null) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No comments available")
                            TextButton(onClick = { thread.load() }) { Text("Try again") }
                        }
                    }
                }
                thread.error?.let { err ->
                    item { ErrorState(err, { thread.load() }) }
                }
            }
            HorizontalDivider()
            // Compose box, like the official app.
            if (signedIn) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).navigationBarsPadding()) {
                    replyTo?.let { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Replying to ${r.author}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { replyTo = null }) { Icon(Icons.Rounded.Close, "Cancel reply", Modifier.size(18.dp)) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(AppGraph.store.account.value?.avatar, 32.dp)
                        androidx.compose.material3.OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text(if (replyTo != null) "Add a reply…" else "Add a comment…") },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        androidx.compose.material3.FilledIconButton(
                            enabled = draft.isNotBlank() && !sending,
                            onClick = {
                                sending = true
                                scope.launch {
                                    val err = thread.post(draft.trim(), replyTo)
                                    sending = false
                                    if (err == null) {
                                        draft = ""; replyTo = null
                                        toast(context, "Posted")
                                    } else toast(context, err)
                                }
                            },
                        ) {
                            if (sending) LoadingIndicator(Modifier.size(24.dp)) else Icon(Icons.AutoMirrored.Rounded.Send, "Post")
                        }
                    }
                }
            } else {
                Text(
                    "Sign in to comment and reply",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp).navigationBarsPadding(),
                )
            }
        }
    }
}

/** Like and dislike for a comment; the like count goes up by one while you like it. */
@Composable
fun CommentThumbs(videoId: String, c: Comment) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rating = CommentRatings[c.id]
    val rate: (Rating) -> Unit = { target -> scope.launch { CommentRatings.rate(videoId, c, target)?.let { toast(context, it) } } }
    val liked = rating == Rating.LIKE
    val disliked = rating == Rating.DISLIKE
    val likes = c.likes + if (liked) 1 else 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).clickable { rate(Rating.LIKE) }.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (liked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                if (liked) "Remove like" else "Like comment",
                Modifier.size(18.dp),
                tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (likes > 0) {
                Text(
                    formatCount(likes.toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
        Icon(
            if (disliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
            if (disliked) "Remove dislike" else "Dislike comment",
            Modifier.padding(start = 4.dp).clip(RoundedCornerShape(50)).clickable { rate(Rating.DISLIKE) }.padding(6.dp).size(18.dp),
            tint = if (disliked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CommentRow(c: Comment, videoId: String?, onLink: (String) -> Unit, onReply: (() -> Unit)?, small: Boolean = false) {
    val text = rememberHtml(c.html, onLink)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (small) 6.dp else 10.dp)) {
        Avatar(c.avatar, if (small) 28.dp else 36.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c.pinned) Icon(Icons.Rounded.PushPin, "Pinned", Modifier.size(14.dp).padding(end = 2.dp))
                Text(
                    c.author,
                    localise = false,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                c.date?.let {
                    Text(
                        it,
                        localise = false,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            // Long comments fold, so one essay doesn't bury the rest.
            var unfolded by remember(c.id) { mutableStateOf(false) }
            var folded by remember(c.id) { mutableStateOf(false) }
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp),
                maxLines = if (unfolded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!unfolded) folded = it.hasVisualOverflow },
                modifier = Modifier.padding(top = 4.dp),
            )
            if (folded || unfolded) {
                Text(
                    if (unfolded) "Show less" else "Read more",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { unfolded = !unfolded }
                        .padding(vertical = 6.dp),
                )
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                videoId?.let { CommentThumbs(it, c) }
                if (c.hearted) {
                    Icon(Icons.Rounded.Favorite, "Hearted by creator", Modifier.padding(start = 16.dp).size(16.dp), tint = Color(0xFFE53935))
                }
                if (onReply != null) {
                    Text(
                        "Reply",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onReply)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
