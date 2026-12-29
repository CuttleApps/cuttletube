package io.github.shoalapps.swordfish.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.SitePlayback
import io.github.shoalapps.swordfish.data.formatDuration
import kotlinx.coroutines.delay

/** What CuttleTube's buttons ask of Vimeo's player. */
class SiteActions(
    val play: (Boolean) -> Unit,
    val seek: (seconds: Double) -> Unit,
    val speed: (Double) -> Unit,
    /** Which captions to show, or null for none. */
    val captions: (Int?) -> Unit,
    val fullScreen: () -> Unit,
)

/** CuttleTube's own buttons, over a video that Vimeo's player shows. */
@Composable
fun SiteControls(state: SitePlayback, fullScreen: Boolean, actions: SiteActions, modifier: Modifier = Modifier) {
    val now by rememberUpdatedState(state)
    var visible by remember { mutableStateOf(true) }
    var poke by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf<String?>(null) }
    val moving = state.going && !state.waiting
    LaunchedEffect(visible, moving, poke, menu) {
        if (visible && moving && menu == null) { delay(3000); visible = false }
    }
    fun jump(by: Int) { actions.seek((now.at + by).coerceIn(0.0, now.length)); poke++ }

    Box(
        modifier.fillMaxSize().testTag("siteControls").pointerInput(Unit) {
            detectTapGestures(
                onTap = { visible = !visible; poke++ },
                onDoubleTap = { jump(AppGraph.store.settings.value.doubleTapSeconds * if (it.x < size.width / 2) -1 else 1) },
            )
        },
    ) {
        AnimatedVisibility(visible || !moving, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f))) {
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { jump(-10) }) {
                        Icon(Icons.Rounded.Replay10, "Back 10 seconds", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    PlayPauseButton(state.going, state.going && state.waiting) { actions.play(!now.going); poke++ }
                    IconButton(onClick = { jump(10) }) {
                        Icon(Icons.Rounded.Forward10, "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
                Column(Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(horizontal = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${formatDuration(state.at.toLong())} / ${formatDuration(state.length.toLong())}",
                            localise = false, color = Color.White, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        if (!state.fixedSpeed) Box {
                            IconButton(onClick = { menu = "speed" }) { Icon(Icons.Rounded.Speed, "Playback speed", tint = Color.White) }
                            DropdownMenu(menu == "speed", { menu = null }) {
                                listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0).forEach { rate ->
                                    Choice("${rate.toString().removeSuffix(".0")}x", rate == state.rate, localise = false) { actions.speed(rate); menu = null }
                                }
                            }
                        }
                        if (state.captions.isNotEmpty()) Box {
                            IconButton(onClick = { menu = "captions" }) {
                                Icon(if (state.caption >= 0) Icons.Rounded.ClosedCaption else Icons.Outlined.ClosedCaption, "Captions", tint = Color.White)
                            }
                            DropdownMenu(menu == "captions", { menu = null }) {
                                Choice("Off", state.caption < 0) { actions.captions(null); menu = null }
                                state.captions.forEachIndexed { i, track ->
                                    Choice(track.label.ifBlank { track.language }, i == state.caption, localise = false) { actions.captions(i); menu = null }
                                }
                            }
                        }
                        IconButton(onClick = { actions.fullScreen(); poke++ }) {
                            Icon(if (fullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White)
                        }
                    }
                    SeekBar(
                        positionMs = (state.at * 1000).toLong(), durationMs = (state.length * 1000).toLong(), bufferedMs = (state.buffered * 1000).toLong(),
                        segments = emptyList(), chapters = emptyList(),
                        onSeek = { actions.seek(it / 1000.0); poke++ }, onDragging = { poke++ },
                    )
                }
            }
        }
    }
}

@Composable
private fun Choice(text: String, chosen: Boolean, localise: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text, localise = localise,
                color = if (chosen) androidx.compose.material3.MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
        },
        onClick = onClick,
    )
}
