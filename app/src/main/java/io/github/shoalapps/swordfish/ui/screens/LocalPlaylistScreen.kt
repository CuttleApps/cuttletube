@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.PlaylistSort
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.searchVideos
import io.github.shoalapps.swordfish.data.watchedIds
import io.github.shoalapps.swordfish.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun LocalPlaylistScreen(id: String, onBack: () -> Unit, onPlay: (List<VideoItem>) -> Unit) {
    val playlists by AppGraph.store.playlists.collectAsState()
    val queue by AppGraph.store.queue.collectAsState()
    val playlist = playlists.firstOrNull { it.id == id }
    val context = LocalContext.current
    val transfer = rememberPlaylistTransfer()
    val list = rememberLazyListState()
    val order = rememberDragOrder(list, playlist?.items.orEmpty()) { AppGraph.store.reorderPlaylist(id, it) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedText = AppLanguage.text("Removed from playlist")
    val undoText = AppLanguage.text("Undo")
    val picking = rememberPicking()
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    val matches = searchVideos(order.items, query)
    fun remove(ids: Set<String>) {
        val removed = playlist?.items.orEmpty().withIndex().filter { it.value.id in ids }
        AppGraph.store.removeFromPlaylist(id, ids)
        scope.launch {
            val answer = snackbar.showSnackbar(removedText, undoText, duration = SnackbarDuration.Short)
            if (answer == SnackbarResult.ActionPerformed) AppGraph.store.putBackInPlaylist(id, removed)
        }
    }
    val history by AppGraph.store.history.collectAsState()
    val positions by AppGraph.store.watchPositions.collectAsState()
    val watched = remember(playlist, history, positions) {
        val ids = watchedIds(history, positions)
        playlist?.items.orEmpty().map { it.id }.filterTo(HashSet()) { it in ids }
    }
    val sortedText = AppLanguage.text("Sorted")
    fun sort(by: PlaylistSort) {
        val before = playlist?.items.orEmpty()
        if (!AppGraph.store.reorderPlaylist(id, by.apply(before).map { it.id })) return
        scope.launch {
            val answer = snackbar.showSnackbar(sortedText, undoText, duration = SnackbarDuration.Short)
            if (answer == SnackbarResult.ActionPerformed) AppGraph.store.reorderPlaylist(id, before.map { it.id })
        }
    }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<VideoItem>?>(null) }
    val play: (List<VideoItem>) -> Unit = { items ->
        if (items.isNotEmpty()) {
            if (queue.isNotEmpty()) pending = items else onPlay(items)
        }
    }
    if (rename && playlist != null) PlaylistNameDialog(playlist.name,
        onDismiss = { rename = false },
        onSave = { AppGraph.store.renamePlaylist(id, it); rename = false })
    if (delete) AlertDialog(
        onDismissRequest = { delete = false },
        title = { Text("Delete playlist?") },
        text = { Text("This removes the playlist from this phone. Downloaded videos stay saved.") },
        confirmButton = { TextButton(onClick = { AppGraph.store.deletePlaylist(id); onBack() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { delete = false }) { Text("Cancel") } },
    )
    pending?.let { items ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Replace queue?") },
            text = { Text("Your queued videos will be replaced by this playlist.") },
            confirmButton = { TextButton(onClick = { pending = null; onPlay(items) }) { Text("Replace") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = LocalBottomPadding.current)) },
        topBar = {
            if (picking.active && playlist != null) PickingBar(picking, matches, "Remove from playlist", onRemove = ::remove)
            else TopAppBar(
                title = { Text(playlist?.name ?: "Playlist", localise = playlist == null) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()), state = list,
            contentPadding = listPadding(LocalBottomPadding.current)) {
            if (playlist == null) item { Text("Playlist not found", modifier = Modifier.padding(16.dp)) }
            else {
                item {
                    Column(Modifier.padding(16.dp)) {
                        Text("${playlist.items.size} videos · Saved on this phone")
                        val seconds = playlist.items.sumOf { it.durationSec.coerceAtLeast(0) }
                        if (seconds >= 60) Text(spokenTime(seconds * 1000), localise = false,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Button(onClick = { play(playlist.items) }, enabled = playlist.items.isNotEmpty()) { Text("Play all") } }
                        item { OutlinedButton(onClick = { play(playlist.items.shuffled()) }, enabled = playlist.items.isNotEmpty()) { Text("Shuffle") } }
                        if (playlist.items.size > 1) item { SortButton(::sort) }
                        if (watched.isNotEmpty()) item { OutlinedButton(onClick = { remove(watched) }) { Text("Remove watched") } }
                        item { OutlinedButton(onClick = {
                            AppGraph.store.addAllToQueue(playlist.items)
                            toast(context, "Added to queue")
                        }, enabled = playlist.items.isNotEmpty()) { Text("Add all to queue") } }
                        item { PlaylistDownloadButton(playlist.items) }
                        item { OutlinedButton(onClick = { transfer.export(listOf(id)) }, enabled = !transfer.busy) { Text("Export playlist") } }
                        item { TextButton(onClick = { rename = true }) { Text("Rename") } }
                        item { TextButton(onClick = { delete = true }) { Text("Delete") } }
                    }
                }
                if (playlist.items.isEmpty()) item {
                    Text("Use Add to playlist on a video to save it here.", modifier = Modifier.padding(16.dp))
                }
                if (playlist.items.size >= WORTH_SEARCHING || query.isNotEmpty()) item(key = "search") {
                    VideoSearchField(query, "Search this playlist") { query = it; picking.clear() }
                }
                if (matches.isEmpty() && searching) item(key = "no-matches") { NoMatches() }
                items(matches, key = { it.id }) { video ->
                    DragRow(
                        order, video,
                        onClick = { play(playlist.items.dropWhile { it.id != video.id }) },
                        onMove = { AppGraph.store.moveInPlaylist(id, video.id, it) },
                        picking = picking,
                        movable = !searching,
                    ) {
                        VideoMenu(video, null, removeLabel = "Remove from playlist", onRemove = { remove(setOf(video.id)) }, onSelect = { picking.toggle(video.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SortButton(onSort: (PlaylistSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text("Sort") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PlaylistSort.entries.forEach { by ->
                DropdownMenuItem(text = { Text(by.label) }, onClick = { open = false; onSort(by) })
            }
        }
    }
}
