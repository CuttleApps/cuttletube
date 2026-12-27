@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.ui.components.Avatar
import io.github.shoalapps.swordfish.ui.components.ChannelSubscribe
import io.github.shoalapps.swordfish.ui.components.EmptyState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.listPadding
import java.text.Collator

/** Every channel you follow, by name, with its bell. One you leave stays listed until the page closes, so you can go back. */
@Composable
fun AllSubscriptionsScreen(onBack: () -> Unit, onChannel: (String) -> Unit) {
    val subs by AppGraph.store.subs.collectAsState()
    var listed by remember { mutableStateOf(subs) }
    LaunchedEffect(subs) {
        val known = listed.mapTo(HashSet()) { it.url }
        listed = listed + subs.filter { it.url !in known }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(listed, query) {
        val names = Collator.getInstance()
        listed.filter { it.name.contains(query.trim(), ignoreCase = true) }.sortedWith { a, b -> names.compare(a.name, b.name) }
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("All subscriptions") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = { Text(subs.size.toString(), localise = false, modifier = Modifier.padding(end = 16.dp)) },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()), contentPadding = listPadding(LocalBottomPadding.current)) {
            if (listed.isEmpty()) {
                item(key = "empty") {
                    EmptyState(Icons.Rounded.Subscriptions, "No subscriptions yet", "Sign in from the You tab, or search for creators and tap Subscribe.")
                }
                return@LazyColumn
            }
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true,
                    placeholder = { Text("Search channels") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                    },
                )
            }
            if (shown.isEmpty()) item(key = "none") { EmptyState(Icons.Rounded.Search, "No matches", "") }
            items(shown, key = { it.url }) { channel -> SubscriptionRow(channel, Modifier.animateItem()) { onChannel(channel.url) } }
        }
    }
}

@Composable
private fun SubscriptionRow(channel: Sub, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(channel.avatar, 44.dp)
        Text(
            channel.name, localise = false, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        ChannelSubscribe(channel)
    }
}
