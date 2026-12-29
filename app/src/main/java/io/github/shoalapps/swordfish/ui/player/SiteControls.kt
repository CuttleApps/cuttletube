package io.github.shoalapps.swordfish.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import io.github.shoalapps.common.player.ControlButton
import io.github.shoalapps.common.player.VideoControls
import io.github.shoalapps.common.player.VideoHandle
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.SitePlayback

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
    val act by rememberUpdatedState(actions)
    val video = remember { SiteVideo({ now }, { act }) }
    var menu by remember { mutableStateOf<String?>(null) }
    val settings by AppGraph.store.settings.collectAsState()
    Box(modifier.fillMaxSize().testTag("siteControls")) {
        VideoControls(
            video,
            fullscreen = fullScreen,
            // The page around it has the way back.
            onLeave = null,
            onFullscreen = { actions.fullScreen() },
            tapSeconds = settings.doubleTapSeconds,
            stay = menu != null || !state.going,
            bottom = { poke ->
                if (!state.fixedSpeed) Box {
                    ControlButton(Icons.Rounded.Speed, "Playback speed") { menu = "speed" }
                    DropdownMenu(menu == "speed", { menu = null }) {
                        listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0).forEach { rate ->
                            Choice("${rate.toString().removeSuffix(".0")}x", rate == state.rate, localise = false) { actions.speed(rate); menu = null; poke() }
                        }
                    }
                }
                if (state.captions.isNotEmpty()) Box {
                    ControlButton(if (state.caption >= 0) Icons.Rounded.ClosedCaption else Icons.Outlined.ClosedCaption, "Captions") { menu = "captions" }
                    DropdownMenu(menu == "captions", { menu = null }) {
                        Choice("Off", state.caption < 0) { actions.captions(null); menu = null; poke() }
                        state.captions.forEachIndexed { i, track ->
                            Choice(track.label.ifBlank { track.language }, i == state.caption, localise = false) { actions.captions(i); menu = null; poke() }
                        }
                    }
                }
            },
        )
    }
}

/** Vimeo's player as the shared controls see it. */
private class SiteVideo(private val now: () -> SitePlayback, private val actions: () -> SiteActions) : VideoHandle {
    override val playing get() = now().going && !now().waiting
    override val waiting get() = now().going && now().waiting
    override val ended get() = false
    override val positionMs get() = (now().at * 1000).toLong()
    override val durationMs get() = (now().length * 1000).toLong()
    override val bufferedMs get() = (now().buffered * 1000).toLong()
    override fun play() = actions().play(true)
    override fun pause() = actions().play(false)
    override fun seekTo(ms: Long) = actions().seek(ms / 1000.0)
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
