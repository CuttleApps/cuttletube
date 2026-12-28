@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.DownloadSort
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.searchVideos
import io.github.shoalapps.swordfish.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Every download, to look through by size when room runs short. */
@Composable
fun DownloadsScreen(onBack: () -> Unit, onVideo: (VideoItem) -> Unit) {
    val offline = AppGraph.offline
    val context = LocalContext.current
    val downloads by offline.videos.collectAsState()
    val removed by offline.removed.collectAsState()
    val progress by offline.progress.collectAsState()
    var sort by rememberSaveable { mutableStateOf(DownloadSort.NEWEST) }
    val picking = rememberPicking()
    val sizes = remember(downloads) { downloads.filter { it.complete }.associate { it.video.id to offline.size(it.video.id) } }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(downloads, sizes, sort, query) {
        val matches = searchVideos(downloads.map { it.video }, query).mapTo(HashSet()) { it.id }
        sort.apply(downloads, sizes).filter { it.video.id in matches }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (picking.active) PickingBar(picking, remember(shown) { shown.map { it.video } }, "Remove", canDownload = false) { ids ->
                AppGraph.scope.launch(Dispatchers.IO) { ids.forEach(offline::remove) }
            }
            else TopAppBar(
                title = { Text("Downloads") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()), contentPadding = listPadding(LocalBottomPadding.current)) {
            if (downloads.isEmpty() && removed.isEmpty()) {
                item(key = "empty") { EmptyState(Icons.Rounded.Download, "Nothing here yet", "Tap Download on a video to keep it offline.") }
                return@LazyColumn
            }
            item(key = "room") {
                Text(
                    "Using ${Formatter.formatShortFileSize(context, sizes.values.sum())} on this phone, with ${Formatter.formatShortFileSize(context, context.filesDir.usableSpace)} free",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "sort") {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DownloadSort.entries) { by ->
                        FilterChip(selected = by == sort, onClick = { sort = by }, label = { Text(by.label) }, shape = RoundedCornerShape(8.dp))
                    }
                }
            }
            if (downloads.size >= WORTH_SEARCHING || query.isNotEmpty()) item(key = "search") {
                VideoSearchField(query, "Search downloads") { query = it; picking.clear() }
            }
            if (shown.isEmpty() && query.isNotBlank()) item(key = "no-matches") { NoMatches() }
            val failed = downloads.filter { it.error != null }
            if (failed.size > 1) item(key = "retry") {
                TextButton(onClick = { failed.forEach { offline.keep(it.video, it.audioOnly) } }, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text("Retry all ${failed.size}")
                }
            }
            items(removed, key = { "removed-" + it.entry.video.id }) { RemovedRow(it, Modifier.animateItem()) }
            items(shown, key = { it.video.id }) { entry ->
                DownloadRow(entry, sizes[entry.video.id], progress[entry.video.id], Modifier.animateItem(), picking) { onVideo(entry.video) }
            }
        }
    }
}
