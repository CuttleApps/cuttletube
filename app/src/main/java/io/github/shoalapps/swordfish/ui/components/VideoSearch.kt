package io.github.shoalapps.swordfish.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text

/** A list shorter than this is quicker to look through than to search. */
const val WORTH_SEARCHING = 8

/** Finds videos in a list on this phone; see [io.github.shoalapps.swordfish.data.searchVideos]. */
@Composable
fun VideoSearchField(query: String, placeholder: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("videoSearch"),
        singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Clear") }
        },
    )
}

@Composable
fun NoMatches() = EmptyState(Icons.Rounded.Search, "No matches", "Try a different title or channel name.")
