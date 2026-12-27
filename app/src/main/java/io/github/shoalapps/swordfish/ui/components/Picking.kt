@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.OfflinePolicy
import io.github.shoalapps.swordfish.data.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The videos of a list picked to do something with together. Holding one down starts it, and tapping adds others. */
@Stable
class Picking(start: Collection<String> = emptyList()) {
    var ids by mutableStateOf(start.toSet())
        private set
    val active get() = ids.isNotEmpty()

    fun toggle(id: String) { ids = if (id in ids) ids - id else ids + id }
    fun all(videos: List<VideoItem>) { ids = videos.mapTo(HashSet()) { it.id } }
    fun clear() { ids = emptySet() }
}

@Composable
fun rememberPicking(): Picking {
    val picking = rememberSaveable(saver = listSaver<Picking, String>(save = { it.ids.toList() }, restore = { Picking(it) })) { Picking() }
    BackHandler(enabled = picking.active) { picking.clear() }
    return picking
}

/** Takes the top bar's place while videos are picked. [videos] is the list as shown, which is the order they're used in. */
@Composable
fun PickingBar(picking: Picking, videos: List<VideoItem>, removeLabel: String? = null, canDownload: Boolean = true, onRemove: (Set<String>) -> Unit = {}) {
    val context = LocalContext.current
    val picked = remember(picking.ids, videos) { videos.filter { it.id in picking.ids } }
    var toPlaylist by remember { mutableStateOf(false) }
    if (toPlaylist) AddToPlaylistDialog(picked, onAdded = picking::clear) { toPlaylist = false }
    TopAppBar(
        title = { Text(picked.size.toString(), localise = false) },
        navigationIcon = { IconButton(onClick = picking::clear) { Icon(Icons.Rounded.Close, "Cancel") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        actions = {
            IconButton(onClick = { picking.all(videos) }) { Icon(Icons.Rounded.SelectAll, "Select all") }
            IconButton(onClick = {
                AppGraph.store.addAllToQueue(picked)
                toast(context, "Added to queue")
                picking.clear()
            }) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") }
            IconButton(onClick = { toPlaylist = true }) { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") }
            if (canDownload) IconButton(onClick = {
                val wanted = OfflinePolicy.toKeep(picked, AppGraph.offline.videos.value)
                if (wanted.isNotEmpty()) AppGraph.scope.launch(Dispatchers.IO) { AppGraph.offline.keepAll(wanted, false) }
                toast(context, if (wanted.isEmpty()) "Everything here is already downloaded" else "Downloads are in the You tab")
                picking.clear()
            }) { Icon(Icons.Rounded.Download, "Download") }
            if (removeLabel != null) IconButton(onClick = {
                onRemove(picked.mapTo(HashSet()) { it.id })
                picking.clear()
            }) { Icon(Icons.Rounded.Delete, removeLabel) }
        },
    )
}

/** Stands where a row's menu is while videos are being picked. */
@Composable
internal fun PickedMark(picked: Boolean) = Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
    Icon(
        if (picked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
        tint = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Clicks as usual. With [picking], holding down picks the video, and so does a tap once any are picked. */
@Composable
internal fun Modifier.pickable(id: String, picking: Picking?, source: MutableInteractionSource? = null, onClick: () -> Unit): Modifier {
    if (picking == null) return clickable(interactionSource = source, indication = ripple(), onClick = onClick)
    val picked = id in picking.ids
    return (if (picked) background(MaterialTheme.colorScheme.secondaryContainer) else this)
        .semantics { if (picking.active) selected = picked }
        .combinedClickable(
            interactionSource = source,
            indication = ripple(),
            onLongClickLabel = AppLanguage.text("Select"),
            onLongClick = { picking.toggle(id) },
        ) { if (picking.active) picking.toggle(id) else onClick() }
}
