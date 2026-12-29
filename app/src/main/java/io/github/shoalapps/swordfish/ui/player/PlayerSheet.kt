@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.swordfish.ui.player

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.shoalapps.swordfish.player.NetworkInfo
import io.github.shoalapps.swordfish.data.of
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalButton
import io.github.shoalapps.common.player.ControlButton
import io.github.shoalapps.common.player.FullscreenVideo
import io.github.shoalapps.common.player.SeekPart
import io.github.shoalapps.common.player.SheetSwipe
import io.github.shoalapps.common.player.VideoControls
import io.github.shoalapps.common.player.VideoHandle
import io.github.shoalapps.common.player.cast.CastButton
import io.github.shoalapps.common.player.cast.OnTvCover
import io.github.shoalapps.common.player.sheetDrag
import io.github.shoalapps.common.player.swipeDownToExit
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import io.github.shoalapps.common.ui.LocalisedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.SbCategories
import io.github.shoalapps.swordfish.data.SbSegment
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.formatCount
import io.github.shoalapps.swordfish.data.formatDuration
import io.github.shoalapps.swordfish.data.onYouTube
import io.github.shoalapps.swordfish.player.CommentThread
import io.github.shoalapps.swordfish.player.MAX_SPEED
import io.github.shoalapps.swordfish.player.MIN_SPEED
import io.github.shoalapps.swordfish.player.formatSpeed
import io.github.shoalapps.swordfish.player.snapSpeed
import io.github.shoalapps.swordfish.player.withTimestamp
import io.github.shoalapps.swordfish.player.PlayerViewModel
import io.github.shoalapps.swordfish.ui.components.Avatar
import io.github.shoalapps.swordfish.ui.components.VideoCard
import io.github.shoalapps.swordfish.ui.components.rememberBranding
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import coil3.compose.AsyncImage
import io.github.shoalapps.swordfish.data.timeAgo
import io.github.shoalapps.swordfish.ui.components.rememberVideoWords
import io.github.shoalapps.swordfish.player.Rating
import io.github.shoalapps.swordfish.ui.Links
import io.github.shoalapps.common.expressive.rememberMorphShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.foundation.interaction.collectIsPressedAsState
import io.github.shoalapps.swordfish.ui.components.LaunchOrigin
import io.github.shoalapps.swordfish.ui.components.pressScale
import io.github.shoalapps.swordfish.ui.components.shareVideo
import io.github.shoalapps.swordfish.ui.components.staggeredReveal
import io.github.shoalapps.swordfish.ui.components.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

private val MiniHeight = 64.dp
/** Height of Material 3 Expressive's short navigation bar. */
private val NavBarHeight = 64.dp

/** Plays a video that was waiting for a connection, while the app is on screen. */
@Composable
private fun CarryOnWhenOnline(vm: PlayerViewModel) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(vm, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var watching = false
            AppGraph.online.collect { online ->
                if (online) {
                    // Android can announce a connection a moment before it can be used.
                    var tries = 0
                    while (NetworkInfo.offline() && tries++ < 10) delay(300)
                    // The news arrives on Android's own thread; the player belongs to the main one.
                    withContext(Dispatchers.Main) { vm.connectionBack(watching) }
                }
                watching = true
            }
        }
    }
}

@Composable
fun PlayerSheet(
    vm: PlayerViewModel,
    bottomBarVisible: Boolean,
    onChannel: (String) -> Unit,
    onPlaylist: (String) -> Unit,
    /** Width of a navigation rail on the left, which the mini player keeps clear of. */
    startInset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    CarryOnWhenOnline(vm)
    BreakReminder(vm)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val slowSpatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Tablets and desktop windows keep the watch page in landscape; only phones jump to full screen.
    val largeScreen = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val wide = io.github.shoalapps.swordfish.ui.components.isWideScreen()
    ResumeSnackbar(vm, wide, bottomBarVisible)

    // Container transform: the tapped thumbnail grows into the player.
    val launch = remember { Animatable(1f) }
    var launchFrom by remember { mutableStateOf<Rect?>(null) }
    // Predictive back: the page shrinks as you swipe back.
    val back = remember { Animatable(0f) }

    LaunchedEffect(vm.sheetNonce) {
        val origin = if (!wide && vm.sheetTarget == 1f && vm.expand.value < 0.5f) LaunchOrigin.take(vm.current?.id) else LaunchOrigin.take(null)
        if (origin != null) {
            launchFrom = origin
            vm.expand.snapTo(1f)
            launch.snapTo(0f)
            launch.animateTo(1f, slowSpatial)
            launchFrom = null
        } else {
            vm.expand.animateTo(vm.sheetTarget, spatial)
        }
    }

    // The spring animation can briefly overshoot 0..1; sizes and paddings must never go negative.
    val p = vm.expand.value.coerceIn(0f, 1f)
    val ambient = AppGraph.store.settings.collectAsState().value.ambientMode &&
        MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isFullscreen = vm.fullscreen || (landscape && !largeScreen && p > 0.99f)
    // Counted, because turning the phone sideways fills the screen without the button being pressed.
    var exits by remember { mutableIntStateOf(0) }
    val exitFullscreen: () -> Unit = { vm.fullscreen = false; exits++ }
    FullscreenEffect(isFullscreen, vm, exits, largeScreen)

    PredictiveBackHandler(enabled = p > 0.5f && !isFullscreen) { events ->
        try {
            events.collect { e -> back.snapTo(e.progress) }
            vm.collapse()
            scope.launch { back.animateTo(0f, spatial) }
        } catch (e: CancellationException) {
            scope.launch { back.animateTo(0f, spatial) }
            throw e
        }
    }

    if (isFullscreen) {
        BackHandler { exitFullscreen() }
        val swipeControls = AppGraph.store.settings.collectAsState().value.swipeGestures
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .then(if (swipeControls) Modifier else Modifier.swipeDownToExit(exitFullscreen)),
        ) {
            FullscreenVideo(
                vm.aspect, AppGraph.store.settings.collectAsState().value.fillScreen,
                onFills = { fills -> AppGraph.store.updateSettings { it.copy(fillScreen = fills) } },
                picture = { zoom -> VideoSurface(vm, Modifier.fillMaxSize(), zoom) },
            ) { PlayerControls(vm, fullscreen = true, onCollapse = exitFullscreen) }
        }
        return
    }

    if (wide) {
        WideSheet(vm, bottomBarVisible, onChannel, onPlaylist, back.value)
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fullH = constraints.maxHeight.toFloat()
        val fullW = constraints.maxWidth.toFloat()
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
        val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val miniH = with(density) { MiniHeight.toPx() }
        val barH = if (bottomBarVisible) with(density) { NavBarHeight.toPx() } + navBottom else navBottom
        val miniTop = fullH - barH - miniH - with(density) { 8.dp.toPx() }
        val travel = miniTop.coerceAtLeast(1f)

        val swipe = remember { SheetSwipe() }
        val follow: (Float) -> Unit = { delta ->
            scope.launch { vm.expand.snapTo((vm.expand.value - delta / travel).coerceIn(0f, 1f)) }
        }
        val settle: (Long) -> Unit = { now ->
            // Swiping up on an open video goes full screen, like the official app.
            if (swipe.fillsScreen(now)) vm.fullscreen = true
            scope.launch {
                val target = swipe.target(vm.expand.value, now)
                vm.restSheet(target)
                vm.expand.animateTo(target, spatial, initialVelocity = -swipe.speed(now) * density.density / travel)
            }
        }

        val b = back.value
        val top = lerpF(miniTop, 0f, p)
        val height = lerpF(miniH, fullH, p)
        val sidePad = lerp(8.dp, 0.dp, p)
        val corner = maxOf(lerp(18.dp, 0.dp, p), lerp(0.dp, 32.dp, b))
        val bg = lerp(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surface, p)
        val videoWidthFull = maxWidth
        val videoW = lerp(MiniHeight * 16f / 9f, videoWidthFull, p)
        val videoH = lerp(MiniHeight, videoWidthFull * 9f / 16f, p)
        val statusPad = with(density) { (statusTop * p).toDp() }
        val launching = launchFrom != null
        val l = launch.value

        // Swipe the mini player sideways to close it.
        val dismissX = remember { Animatable(0f) }
        val fullWpx = fullW
        val dismissState = rememberDraggableState { d -> scope.launch { dismissX.snapTo(dismissX.value + d) } }
        LaunchedEffect(vm.current?.id) { dismissX.snapTo(0f) }
        Surface(
            color = bg,
            shape = RoundedCornerShape(corner),
            shadowElevation = lerp(6.dp, 0.dp, p),
            modifier = Modifier
                .offset { IntOffset(dismissX.value.roundToInt(), top.roundToInt()) }
                .graphicsLayer { alpha = 1f - (kotlin.math.abs(dismissX.value) / fullWpx).coerceIn(0f, 0.9f) }
                .draggable(
                    state = dismissState,
                    orientation = Orientation.Horizontal,
                    enabled = p < 0.05f,
                    onDragStopped = { v ->
                        if (kotlin.math.abs(dismissX.value) > fullWpx * 0.35f || kotlin.math.abs(v) > 1500f) {
                            dismissX.animateTo(if (dismissX.value + v * 0.1f > 0) fullWpx else -fullWpx, tween(160))
                            vm.close()
                        } else {
                            dismissX.animateTo(0f, spatial)
                        }
                    },
                )
                .graphicsLayer {
                    val s = 1f - 0.1f * b
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 0.35f)
                    alpha = if (launching) l.coerceIn(0f, 1f) else 1f
                }
                .padding(start = lerp(startInset, 0.dp, p))
                .padding(horizontal = sidePad)
                .fillMaxWidth()
                .height(with(density) { height.toDp() }),
        ) {
          Box(Modifier.fillMaxSize()) {
            // Ambient mode: a soft glow of the video's colours behind the player.
            if (ambient && p > 0.05f && android.os.Build.VERSION.SDK_INT >= 31) {
                AsyncImage(
                    model = vm.current?.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(statusPad + videoH + 64.dp)
                        .graphicsLayer {
                            alpha = 0.32f * p
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(0.55f to Color.Black, 1f to Color.Transparent),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        }
                        .blur(70.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded),
                )
            }
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(statusPad))
                Box {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(videoH)
                            .testTag("playerVideo")
                            .sheetDrag(swipe, { vm.expand.value }, follow, settle)
                            .clickable(enabled = p < 0.05f) { vm.showSheet(1f) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .width(videoW)
                                .height(videoH)
                                .clip(RoundedCornerShape(lerp(12.dp, 0.dp, p)))
                                .background(Color.Black),
                        ) {
                            VideoSurface(vm, Modifier.fillMaxSize())
                            if (p > 0.6f) {
                                PlayerControls(
                                    vm,
                                    fullscreen = false,
                                    onCollapse = { vm.collapse() },
                                    modifier = Modifier.alpha(((p - 0.6f) / 0.4f).coerceIn(0f, 1f)),
                                )
                            }
                        }
                        if (p < 0.4f) MiniInfo(vm, Modifier.alpha(1f - p / 0.4f).weight(1f))
                    }
                    // Thin progress line on the mini player
                    if (p < 0.2f && vm.durationMs > 0) {
                        val frac = (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f)
                        val primary = MaterialTheme.colorScheme.primary
                        Canvas(Modifier.fillMaxWidth().height(2.dp).align(Alignment.BottomStart).alpha(1f - p / 0.2f)) {
                            drawRect(primary, size = Size(size.width * frac, size.height))
                        }
                    }
                }
                if (p > 0.02f) {
                    WatchDetails(
                        vm,
                        onChannel,
                        onPlaylist,
                        Modifier
                            .weight(1f)
                            .alpha(p)
                            .graphicsLayer {
                                translationY = if (launching) (1f - l) * 64.dp.toPx() else 0f
                            },
                    )
                }
            }
          }
        }

        // The thumbnail flying from the feed into the player.
        val from = launchFrom
        if (from != null) {
            val toTop = statusTop
            val toH = fullW * 9f / 16f
            val x = lerpF(from.left, 0f, l)
            val y = lerpF(from.top, toTop, l)
            val w = lerpF(from.width, fullW, l)
            val h = lerpF(from.height, toH, l)
            AsyncImage(
                model = vm.current?.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                    .clip(RoundedCornerShape(lerp(12.dp, 0.dp, l.coerceIn(0f, 1f))))
                    .background(Color.Black),
            )
        }
    }
}

/**
 * Tablet and desktop layout: a floating video card in the corner that opens into a two-pane
 * watch page, video and details on the left and related videos down the right.
 */
@Composable
private fun WideSheet(vm: PlayerViewModel, bottomBarVisible: Boolean, onChannel: (String) -> Unit, onPlaylist: (String) -> Unit, back: Float) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val p = vm.expand.value.coerceIn(0f, 1f)
        val fullW = constraints.maxWidth.toFloat()
        val fullH = constraints.maxHeight.toFloat()
        val margin = with(density) { 16.dp.toPx() }
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
        val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val barH = if (bottomBarVisible) with(density) { NavBarHeight.toPx() } + navBottom else navBottom
        val cardW = with(density) { 400.dp.toPx() }.coerceAtMost(fullW * 0.45f)
        val cardH = cardW * 9f / 16f
        val miniLeft = fullW - cardW - margin
        val miniTop = fullH - barH - cardH - margin
        val travel = miniTop.coerceAtLeast(1f)
        val swipe = remember { SheetSwipe() }
        val follow: (Float) -> Unit = { delta ->
            scope.launch { vm.expand.snapTo((vm.expand.value - delta / travel).coerceIn(0f, 1f)) }
        }
        // The video column is the whole card when small, about two thirds of the window when open.
        val pad = lerp(0.dp, 16.dp, p)
        val padPx = with(density) { pad.toPx() }
        val paneW = lerpF(cardW, fullW * 0.66f, p)
        val videoH = (paneW - 2 * padPx) * 9f / 16f

        Surface(
            color = lerp(Color.Black, MaterialTheme.colorScheme.surface, p),
            shape = RoundedCornerShape(maxOf(lerp(16.dp, 0.dp, p), lerp(0.dp, 32.dp, back))),
            shadowElevation = lerp(8.dp, 0.dp, p),
            modifier = Modifier
                .offset { IntOffset(lerpF(miniLeft, 0f, p).roundToInt(), lerpF(miniTop, 0f, p).roundToInt()) }
                .graphicsLayer {
                    val s = 1f - 0.06f * back
                    scaleX = s
                    scaleY = s
                }
                .size(with(density) { lerpF(cardW, fullW, p).toDp() }, with(density) { lerpF(cardH, fullH, p).toDp() }),
        ) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.width(with(density) { paneW.toDp() }).fillMaxHeight()) {
                    Spacer(Modifier.height(with(density) { (statusTop * p).toDp() } + pad))
                    Box(
                        Modifier
                            .padding(horizontal = pad)
                            .fillMaxWidth()
                            .height(with(density) { videoH.toDp() })
                            .clip(RoundedCornerShape(lerp(0.dp, 16.dp, p)))
                            .background(Color.Black)
                            .sheetDrag(swipe, { vm.expand.value }, follow) { now ->
                                scope.launch {
                                    val target = swipe.target(vm.expand.value, now)
                                    vm.restSheet(target)
                                    vm.expand.animateTo(target, spatial, initialVelocity = -swipe.speed(now) * density.density / travel)
                                }
                            }
                            .clickable(enabled = p < 0.05f) { vm.showSheet(1f) },
                    ) {
                        VideoSurface(vm, Modifier.fillMaxSize())
                        if (p > 0.6f) {
                            PlayerControls(vm, fullscreen = false, onCollapse = { vm.collapse() }, modifier = Modifier.alpha(((p - 0.6f) / 0.4f).coerceIn(0f, 1f)))
                        }
                        if (p < 0.05f) MiniCardOverlay(vm)
                    }
                    if (p > 0.02f) WatchDetails(vm, onChannel, onPlaylist, Modifier.weight(1f).alpha(p), includeRelated = false)
                }
                if (p > 0.02f) {
                    RelatedPane(
                        vm,
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .alpha(p)
                            .padding(top = with(density) { (statusTop * p).toDp() } + pad),
                    )
                }
            }
        }
    }
}

/** Play/pause and close on the floating card, plus a thin progress line. */
@Composable
private fun MiniCardOverlay(vm: PlayerViewModel) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f))) {
        IconButton(onClick = vm::close, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(Icons.Rounded.Close, "Close", tint = Color.White)
        }
        FilledTonalIconButton(
            onClick = vm::togglePlay,
            shape = rememberMorphShape(MaterialShapes.Circle, MaterialShapes.Cookie6Sided, if (vm.isPlaying || vm.waiting) 1f else 0f, 60f),
            modifier = Modifier.align(Alignment.Center).size(52.dp),
        ) {
            val going = vm.isPlaying || vm.waiting
            Icon(if (going) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (going) "Pause" else "Play")
        }
        if (vm.durationMs > 0) {
            val frac = (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f)
            val primary = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxWidth().height(3.dp).align(Alignment.BottomStart)) {
                drawRect(primary, size = Size(size.width * frac, size.height))
            }
        }
    }
}

/** Related videos as compact rows, for the right-hand column of the wide watch page. */
@Composable
private fun RelatedPane(vm: PlayerViewModel, modifier: Modifier) {
    val settings by AppGraph.store.settings.collectAsState()
    if (settings.hideRelated) return
    val navPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(modifier, contentPadding = PaddingValues(end = 8.dp, bottom = 24.dp + navPad)) {
        itemsIndexed(vm.related, key = { _, v -> "r" + v.id }) { i, v ->
            io.github.shoalapps.swordfish.ui.components.VideoRow(v, { vm.open(v) }, Modifier.animateItem().staggeredReveal(i), suggested = true)
        }
    }
}

@Composable
private fun MiniInfo(vm: PlayerViewModel, modifier: Modifier) {
    val item = vm.current
    Row(modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                item?.title.orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item?.channelName.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilledTonalIconButton(
            onClick = vm::togglePlay,
            shape = rememberMorphShape(MaterialShapes.Circle, MaterialShapes.Cookie6Sided, if (vm.isPlaying || vm.waiting) 1f else 0f, 60f),
        ) {
            AnimatedContent(vm.isPlaying || vm.waiting, transitionSpec = { scaleIn() + fadeIn() togetherWith scaleOut() + fadeOut() }, label = "mini") {
                Icon(if (it) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (it) "Pause" else "Play")
            }
        }
        IconButton(onClick = vm::close) { Icon(Icons.Rounded.Close, "Close") }
    }
}

/** Draws video onto a TextureView so it animates smoothly with the sheet. */
@Composable
fun VideoSurface(vm: PlayerViewModel, modifier: Modifier = Modifier, zoom: () -> Float = { 1f }) {
    Box(modifier.background(Color.Black).testTag("video-surface"), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { vm.player.setVideoTextureView(it) } },
            onRelease = { vm.player.clearVideoTextureView(it) },
            modifier = Modifier.fillMaxSize().wrapContentSize().aspectRatio(vm.aspect).graphicsLayer { scaleX = zoom(); scaleY = zoom() },
        )
        // Show the thumbnail until the first video frame arrives, like the official app.
        androidx.compose.animation.AnimatedVisibility(!vm.firstFrame, enter = fadeIn(), exit = fadeOut()) {
            AsyncImage(
                model = vm.current?.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (vm.onTv) BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            // The mini player has no room for the TV's name.
            if (maxWidth < 220.dp) Icon(Icons.Rounded.CastConnected, "Playing on a TV", tint = Color.White) else OnTvCover()
        }
        // Errors sit on the video, where you're looking, with what you can do about them.
        vm.error?.let { message -> BoxWithConstraints(Modifier.fillMaxSize()) {
            val context = LocalContext.current
            // The mini player has no room for a sentence.
            if (maxWidth < 220.dp) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ErrorOutline, message, tint = Color.White)
            } else Column(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(message, color = Color.White, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = vm::retry) { Text("Try again") }
                    if (vm.onlyYouTubeCanPlay) {
                        androidx.compose.material3.Button(onClick = {
                            val id = vm.current?.id ?: return@Button
                            vm.close()
                            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$id"))) }
                        }) { Text("Open in YouTube") }
                    }
                }
            }
        } }
        // Captions, YouTube style: white text on a dark box near the bottom.
        val caption = vm.captionText
        if (caption != null && vm.captionTrack != null) BoxWithConstraints(Modifier.fillMaxSize()) {
            val chosen = AppGraph.store.settings.collectAsState().value.captionSize
            val size = io.github.shoalapps.swordfish.player.Captions.textSize(maxWidth.value, chosen)
            if (size != null) Text(
                caption,
                localise = false,
                color = Color.White,
                fontSize = size.sp,
                lineHeight = (size * 1.33f).sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 24.dp, end = 24.dp, bottom = 36.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun FullscreenEffect(fullscreen: Boolean, vm: PlayerViewModel, exits: Int, largeScreen: Boolean) {
    val view = LocalView.current
    val activity = LocalContext.current as? Activity ?: return
    LaunchedEffect(vm.fullscreen, exits) {
        if (vm.fullscreen) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else if (exits > 0 || activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            // A phone still held sideways would go straight back to full screen, so it stays upright
            // until it has been turned upright.
            if (!largeScreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                awaitUpright(activity)
            }
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    // Closing the player part way through any of this must not leave the app stuck one way round.
    DisposableEffect(Unit) {
        onDispose {
            if (!vm.fullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    DisposableEffect(fullscreen) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (fullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }
}

/** Waits until the phone is held upright, or a moment on devices that can't tell. */
private suspend fun awaitUpright(context: android.content.Context) {
    val turned = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    val listener = object : android.view.OrientationEventListener(context) {
        override fun onOrientationChanged(degrees: Int) {
            if (degrees in 0..30 || degrees >= 330) turned.trySend(Unit)
        }
    }
    if (!listener.canDetectOrientation()) { delay(2500); return }
    listener.enable()
    try { turned.receive() } finally { listener.disable() }
}

// ---------------- Controls ----------------

@Composable
fun PlayerControls(
    vm: PlayerViewModel,
    fullscreen: Boolean,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Nothing to control while the video can't play; keep only the way out, clear of the error's buttons.
    if (vm.error != null) {
        Box(modifier.fillMaxSize()) {
            IconButton(onClick = onCollapse, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                Icon(if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.KeyboardArrowDown, "Minimise", tint = Color.White)
            }
        }
        return
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(vm) {
        vm.controlsShown = true
        onPauseOrDispose { vm.controlsShown = false }
    }
    var showOptions by remember { mutableStateOf(false) }
    var casting by remember { mutableStateOf(false) }
    val settings by AppGraph.store.settings.collectAsState()
    val chapter = vm.chapters.getOrNull(vm.chapterIndex)
    val frames = vm.seekFrames
    VideoControls(
        remember(vm) { Watching(vm) },
        fullscreen = fullscreen,
        onLeave = onCollapse,
        modifier = modifier,
        onFullscreen = { if (fullscreen) onCollapse() else vm.fullscreen = true },
        note = chapter?.title,
        tapSeconds = settings.doubleTapSeconds,
        levels = settings.swipeGestures,
        stay = showOptions || casting || vm.onTv,
        parts = vm.segments.map { SeekPart((it.startSec * 1000).toLong(), (it.endSec * 1000).toLong(), SbCategories.of(it.category)?.color ?: Color.Green) },
        marks = vm.chapters.map { it.startMs },
        preview = { ms, widest -> SeekPreview(frames, ms, vm.chapters.lastOrNull { it.startMs <= ms }?.title, widest) },
        top = {
            CastButton { casting = it }
            ControlButton(Icons.Rounded.Tune, "Quality and speed") { showOptions = true }
        },
        bottom = { poke ->
            IconButton(onClick = { vm.toggleCaptions(); poke() }, enabled = vm.captionTracks.isNotEmpty()) {
                Icon(
                    if (vm.captionTrack != null) Icons.Rounded.ClosedCaption else Icons.Outlined.ClosedCaption,
                    "Captions",
                    tint = if (vm.captionTracks.isEmpty()) Color.White.copy(alpha = 0.4f) else Color.White,
                )
            }
        },
        over = { SkipNotes(vm) },
    )

    vm.upNext?.let { next -> UpNextCard(next, vm.upNextSeconds, onPlay = vm::playUpNext, onCancel = vm::cancelUpNext) }

    if (showOptions) PlayerOptionsSheet(vm) { showOptions = false }
}

/** The open video as the shared controls see it, on this phone or on a TV. */
private class Watching(private val vm: PlayerViewModel) : VideoHandle {
    override val playing get() = vm.isPlaying
    override val waiting get() = vm.waiting
    // The button starts a finished video again, and stays an ordinary Play.
    override val ended get() = false
    override val positionMs get() = vm.positionMs
    override val durationMs get() = vm.durationMs
    override val bufferedMs get() = vm.bufferedMs
    override fun play() { if (!playing && !waiting) vm.togglePlay() }
    override fun pause() { if (playing || waiting) vm.togglePlay() }
    override fun toggle() = vm.togglePlay()
    override fun seekTo(ms: Long) = vm.seekTo(ms)
    override fun seekBy(ms: Long) = vm.seekBy(ms)
    override fun hold(fast: Boolean) = vm.holdFast(fast)
}

/** What SponsorBlock skipped, or asks to skip. */
@Composable
private fun BoxScope.SkipNotes(vm: PlayerViewModel) {
    // The same place asks about a segment you'd rather decide on yourself.
    vm.askSkip?.takeIf { vm.skipped == null }?.let { seg ->
        FilledTonalButton(onClick = vm::skipAsked, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 48.dp)) {
            Text("Skip ${segmentName(seg)}")
        }
    }

    // SponsorBlock "Skipped" pill
    AnimatedVisibility(
        vm.skipped != null,
        enter = slideInHorizontally { it } + fadeIn(),
        exit = slideOutHorizontally { it } + fadeOut(),
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 48.dp),
    ) {
        val skippedName = segmentName(vm.skipped)
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Skipped $skippedName",
                    style = MaterialTheme.typography.labelLarge,
                )
                TextButton(onClick = vm::undoSkip) { Text("Undo") }
            }
        }
    }
}

@Composable
private fun segmentName(segment: SbSegment?): String {
    val label = segment?.let { SbCategories.of(it.category)?.label } ?: "Segment"
    // Only English reads better in small letters here; German nouns, for one, keep their capital.
    return io.github.shoalapps.swordfish.AppLanguage.text(label).let { if (it == label) it.lowercase() else it }
}

/** YouTube's player settings: a list that slides into each option. */
@Composable
private fun PlayerOptionsSheet(vm: PlayerViewModel, onDismiss: () -> Unit) {
    val settings by AppGraph.store.settings.collectAsState()
    val context = LocalContext.current
    var page by remember { mutableStateOf("main") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState != "main"
                (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            label = "options",
        ) { current ->
            // Scrolls, for the longer pages on a short (landscape) screen.
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                when (current) {
                    "main" -> {
                        OptionRow(Icons.Rounded.Tune, "Quality", if (vm.listening) "Sound only" else "${vm.quality}p") { page = "quality" }
                        OptionRow(Icons.Rounded.Speed, "Playback speed", if (vm.speed == 1f) "Normal" else formatSpeed(vm.speed)) { page = "speed" }
                        OptionRow(Icons.Rounded.Tune, "Audio track",
                            vm.audioTracks.firstOrNull { it.id == vm.audioTrackId }?.label ?: "Unavailable") {
                            if (vm.audioTracks.isNotEmpty()) page = "audio"
                        }
                        val boost = io.github.shoalapps.swordfish.player.Sound.BOOSTS.getOrNull(settings.volumeBoost)?.first ?: "Off"
                        OptionRow(
                            Icons.Rounded.GraphicEq,
                            "Sound",
                            if (settings.volumeBoost > 0) boost else if (settings.skipSilence) "Skip silences" else "Normal",
                        ) { page = "sound" }
                        OptionRow(
                            Icons.Rounded.ClosedCaption,
                            "Captions",
                            vm.captionTrack?.label ?: if (vm.captionTracks.isEmpty()) "Unavailable" else "Off",
                        ) { if (vm.captionTracks.isNotEmpty()) page = "captions" }
                        OptionRow(
                            Icons.Rounded.Bedtime,
                            "Sleep timer",
                            when (vm.sleepMinutes) { 0 -> "Off"; -1 -> "End of video"; else -> "${formatDuration(vm.sleepSecondsLeft)} left" },
                        ) { page = "sleep" }
                        val canRepeat = vm.canRepeat
                        OptionRow(
                            Icons.Rounded.RepeatOne,
                            "Repeat a section",
                            if (!canRepeat) "Unavailable" else sectionText(vm.repeat.startMs, vm.repeat.endMs),
                        ) { if (canRepeat) page = "repeat" }
                        SwitchRow(Icons.Rounded.Fullscreen, "Zoom to fill screen", settings.fillScreen) {
                            AppGraph.store.updateSettings { it.copy(fillScreen = !it.fillScreen) }
                        }
                        SwitchRow(Icons.Rounded.Repeat, "Loop video", settings.loopVideo) { vm.toggleLoop() }
                        SwitchRow(Icons.Rounded.SlowMotionVideo, "Autoplay", settings.autoplayNext) { vm.toggleAutoplay() }
                        val item = vm.current
                        if (item != null && !vm.loading && !vm.isLive) {
                            val seconds = vm.positionMs / 1000
                            OptionRow(Icons.Rounded.Share, "Share at current time", formatDuration(seconds)) {
                                val link = io.github.shoalapps.swordfish.data.FeedFilter.shareUrl(item.id, item.url, seconds)
                                shareVideo(context, withTimestamp(link, seconds))
                                onDismiss()
                            }
                        }
                    }
                    "quality" -> {
                        SheetTitle("Quality for current video") { page = "main" }
                        if (vm.canListen) PickRow("Sound only", vm.listening) { if (!vm.listening) vm.toggleListening(); onDismiss() }
                        vm.qualities.ifEmpty { listOf(vm.quality) }.forEach { q ->
                            PickRow("${q}p" + if (q >= 2160) " 4K" else if (q >= 1440) " HD" else if (q >= 720) " HD" else "", q == vm.quality && !vm.listening) {
                                vm.changeQuality(q); onDismiss()
                            }
                        }
                    }
                    "audio" -> {
                        SheetTitle("Audio track") { page = "main" }
                        vm.audioTracks.forEach { track ->
                            PickRow(track.label, track.id == vm.audioTrackId) { vm.changeAudioTrack(track.id); onDismiss() }
                        }
                    }
                    "speed" -> {
                        SheetTitle("Playback speed") { page = "main" }
                        // Applied when you let go, so dragging doesn't save every step.
                        var slid by remember(vm.speed) { mutableFloatStateOf(vm.speed) }
                        Text(
                            formatSpeed(slid),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        Slider(
                            value = slid,
                            onValueChange = { slid = snapSpeed(it) },
                            onValueChangeFinished = { vm.changeSpeed(slid) },
                            valueRange = MIN_SPEED..MAX_SPEED,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                        val whose = vm.current?.takeIf { it.channelUrl != null }?.channelName.orEmpty()
                        if (whose.isNotBlank()) {
                            val kept = vm.keepsChannelSpeed(AppGraph.store.settings.collectAsState().value)
                            SwitchRow(Icons.Rounded.Speed, "Always for $whose", kept) { vm.keepChannelSpeed(!kept) }
                        }
                        listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f).forEach { sp ->
                            PickRow(if (sp == 1f) "Normal" else formatSpeed(sp), abs(sp - vm.speed) < 0.01f) { vm.changeSpeed(sp); onDismiss() }
                        }
                    }
                    "sound" -> {
                        SheetTitle("Sound") { page = "main" }
                        SwitchRow(Icons.Rounded.GraphicEq, "Skip silences", settings.skipSilence) {
                            AppGraph.store.updateSettings { it.copy(skipSilence = !it.skipSilence) }
                        }
                        Text(
                            "Plays past the pauses. Good for talks and podcasts, less so for music.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Text(
                            "Boost quiet videos",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp),
                        )
                        io.github.shoalapps.swordfish.player.Sound.BOOSTS.forEachIndexed { i, (name, _) ->
                            PickRow(name, settings.volumeBoost == i) { AppGraph.store.updateSettings { it.copy(volumeBoost = i) } }
                        }
                        OptionRow(Icons.Rounded.ErrorOutline, "Sound cutting out?", "") { page = "interruptions" }
                    }
                    "interruptions" -> {
                        SheetTitle("Sound cutting out?") { page = "sound" }
                        InterruptionList(io.github.shoalapps.swordfish.player.Interruptions.log)
                    }
                    "captions" -> {
                        SheetTitle("Captions") { page = "main" }
                        PickRow("Off", vm.captionTrack == null) { vm.selectCaptions(null); onDismiss() }
                        vm.captionTracks.forEach { t ->
                            PickRow(t.label, vm.captionTrack == t) { vm.selectCaptions(t); onDismiss() }
                        }
                        Text(
                            "Text size",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp),
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            io.github.shoalapps.swordfish.player.Captions.SIZES.forEachIndexed { i, (name, _) ->
                                androidx.compose.material3.FilterChip(
                                    selected = settings.captionSize == i,
                                    onClick = { AppGraph.store.updateSettings { it.copy(captionSize = i) } },
                                    label = { Text(name) },
                                )
                            }
                        }
                    }
                    "sleep" -> {
                        SheetTitle("Sleep timer") { page = "main" }
                        if (vm.sleepMinutes > 0) {
                            OptionRow(Icons.Rounded.Add, "Add 10 minutes", "${formatDuration(vm.sleepSecondsLeft)} left") { vm.extendSleepTimer() }
                        }
                        io.github.shoalapps.swordfish.player.sleepChoices.forEach { m ->
                            val label = when (m) { 0 -> "Off"; -1 -> "End of video"; else -> "$m minutes" }
                            PickRow(label, vm.sleepMinutes == m) { vm.setSleepTimer(m); onDismiss() }
                        }
                    }
                    "repeat" -> {
                        SheetTitle("Repeat a section") { page = "main" }
                        var rejected by remember { mutableStateOf(false) }
                        val section = vm.repeat
                        Text(
                            "Current time: ${formatDuration(vm.positionMs / 1000)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        OptionRow(Icons.Rounded.Flag, "Set start here", section.startMs?.let { formatDuration(it / 1000) } ?: "Not set") {
                            vm.setRepeatStart()
                            rejected = false
                        }
                        OptionRow(Icons.Rounded.Flag, "Set end here", section.endMs?.let { formatDuration(it / 1000) } ?: "Not set") {
                            rejected = !vm.setRepeatEnd()
                        }
                        if (rejected) {
                            Text(
                                if (section.startMs == null) "Set the start first" else "The end must be at least a second after the start",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                        if (section.startMs != null) {
                            OptionRow(Icons.Rounded.Close, "Clear", "") { vm.clearRepeat(); rejected = false }
                        }
                    }
                }
            }
        }
    }
}

/** What stopped the sound lately, newest first, and a way to pass it on. */
@Composable
internal fun InterruptionList(log: io.github.shoalapps.swordfish.player.InterruptionLog) {
    val context = LocalContext.current
    val clock = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT) }
    Text(
        if (log.entries.isEmpty()) "Nothing has interrupted the sound since the app opened. If it cuts out, look here again."
        else "What interrupted the sound, newest first. This stays on your phone unless you copy it.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    if (log.entries.isEmpty()) return
    FilledTonalButton(
        onClick = {
            val text = "CuttleTube ${io.github.shoalapps.swordfish.BuildConfig.VERSION_NAME}, Android ${android.os.Build.VERSION.RELEASE}\n" +
                log.text { clock.format(java.util.Date(it)) }
            context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("CuttleTube", text))
            toast(context, "Copied")
        },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) { Text("Copy") }
    log.entries.forEach { entry ->
        androidx.compose.material3.ListItem(
            headlineContent = { Text(entry.what.label) },
            supportingContent = { Text(clock.format(java.util.Date(entry.atMs)) + if (entry.times > 1) "  ×${entry.times}" else "", localise = false) },
            colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

/** "1:02 – 2:10", or "Off" until there's a start. */
private fun sectionText(startMs: Long?, endMs: Long?): String =
    if (startMs == null) "Off" else "${formatDuration(startMs / 1000)} – ${endMs?.let { formatDuration(it / 1000) } ?: "…"}"

@Composable
private fun OptionRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, null) },
        trailingContent = {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, checked: Boolean, onToggle: () -> Unit) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, null) },
        trailingContent = { androidx.compose.material3.Switch(checked = checked, onCheckedChange = { onToggle() }) },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onToggle),
    )
}

@Composable
private fun SheetTitle(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
        leadingContent = {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

// ---------------- Watch page details (laid out like the official app) ----------------

@Composable
internal fun rememberHtml(html: String?, onLink: (String) -> Unit): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    return remember(html, linkColor) {
        if (html.isNullOrBlank()) return@remember AnnotatedString("")
        val prepared = if (html.contains("<br", ignoreCase = true)) html else html.replace("\n", "<br>")
        runCatching {
            AnnotatedString.fromHtml(
                prepared,
                linkStyles = TextLinkStyles(SpanStyle(color = linkColor)),
                linkInteractionListener = { link -> (link as? LinkAnnotation.Url)?.url?.let(onLink) },
            )
        }.getOrElse { AnnotatedString(html) }
    }
}

@Composable
private fun WatchDetails(vm: PlayerViewModel, onChannel: (String) -> Unit, onPlaylist: (String) -> Unit, modifier: Modifier, includeRelated: Boolean = true) {
    val item = vm.current
    val info = vm.info
    val subs by AppGraph.store.subs.collectAsState()
    val context = LocalContext.current
    var showDescription by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showTranscript by remember { mutableStateOf(false) }
    var showMoments by remember { mutableStateOf(false) }
    val moments by AppGraph.store.moments.collectAsState()
    var showPlaylist by remember { mutableStateOf(false) }
    if (showPlaylist && item != null) io.github.shoalapps.swordfish.ui.components.AddToPlaylistDialog(item) { showPlaylist = false }
    val onLink: (String) -> Unit = { url ->
        Links.route(
            context = context,
            url = url,
            currentVideoId = info?.id ?: item?.id,
            seekToMs = { ms ->
                vm.seekTo(ms)
                showDescription = false
                showComments = false
            },
            openVideo = { u, start ->
                showDescription = false
                showComments = false
                vm.openUrl(u, start)
            },
            openChannel = { url2 ->
                showDescription = false
                showComments = false
                onChannel(url2)
            },
            openPlaylist = { id ->
                showDescription = false
                showComments = false
                onPlaylist(id)
            },
        )
    }

    val settings by AppGraph.store.settings.collectAsState()
    // Comments and the description open in place of the details, under the video, so it stays in view.
    if (showQueue) {
        BackHandler { showQueue = false }
        QueuePanel(vm.queueMessage, modifier, onPlay = vm::jumpToQueue, onNext = { vm.next() }) { showQueue = false }
        return
    }
    if (showTranscript && vm.captionTracks.isNotEmpty()) {
        BackHandler { showTranscript = false }
        TranscriptPanel(vm.captionTracks, { vm.positionMs }, io.github.shoalapps.swordfish.player.Captions::load, vm::seekTo, modifier) { showTranscript = false }
        return
    }
    if (showMoments && item != null) {
        BackHandler { showMoments = false }
        Column(modifier.fillMaxWidth()) {
            PanelHeader("Moments", { showMoments = false })
            io.github.shoalapps.swordfish.ui.components.MomentsEditor(
                remember(moments, item.id) { moments.of(item.id) },
                positionMs = { vm.positionMs },
                onSave = { at, note -> AppGraph.store.saveMoment(item, at, note) },
                onOpen = { vm.seekTo(it.positionMs) },
                onRemove = { AppGraph.store.removeMoment(it.id) },
                modifier = Modifier.weight(1f),
            )
        }
        return
    }
    if (showComments) {
        BackHandler { showComments = false }
        CommentsPanel(vm.comments, onLink, modifier) { showComments = false }
        return
    }
    if (showDescription && item != null) {
        BackHandler { showDescription = false }
        DescriptionPanel(vm, onLink, modifier) { showDescription = false }
        return
    }
    val navPad = if (includeRelated) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(modifier.fillMaxWidth(), state = io.github.shoalapps.swordfish.ui.components.rememberCachedListState(), contentPadding = PaddingValues(bottom = 24.dp + navPad)) {
        if (item != null) {
            item(key = "head") {
                val branding = rememberBranding(item)
                Column(
                    Modifier
                        .fillMaxWidth()
                        // An unlisted video on another site comes without a description.
                        .clickable(enabled = item.onYouTube || !info?.description?.content.isNullOrBlank()) { showDescription = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Text(
                        branding?.title ?: item.title,
                        localise = false,
                        style = MaterialTheme.typography.titleLargeEmphasized.copy(fontSize = 18.sp, lineHeight = 24.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val words = rememberVideoWords()
                    val meta = listOfNotNull(
                        words.views(info?.viewCount?.takeIf { it >= 0 }?.let { item.copy(views = it, viewsText = null) } ?: item),
                        info?.let { i -> runCatching { i.uploadDate?.offsetDateTime()?.toEpochSecond() }.getOrNull()?.let(::timeAgo) }?.let(words::ago)
                            ?: words.uploaded(item),
                    ).filter { it.isNotBlank() }.joinToString("  ")
                    val site = io.github.shoalapps.swordfish.data.SiteLink.of(item.url)?.site
                    Text(
                        listOfNotNull(site?.label, meta.ifBlank { null }, "...more".takeIf { site == null || !info?.description?.content.isNullOrBlank() }).joinToString("  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            item(key = "channel") {
                val channelUrl = info?.uploaderUrl ?: item.channelUrl
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = channelUrl != null) { channelUrl?.let(onChannel) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(item.channelAvatar ?: info?.uploaderAvatars?.firstOrNull()?.url ?: io.github.shoalapps.swordfish.ui.components.rememberChannelAvatar(channelUrl), 36.dp)
                    // Name and count share the space left of the button; a long name ellipsizes first.
                    Row(Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.channelName,
                            localise = false,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 12.dp).weight(1f, fill = false),
                        )
                        val subCount = info?.uploaderSubscriberCount ?: -1L
                        if (subCount >= 0) {
                            Text(
                                rememberVideoWords().count(subCount),
                                localise = false,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                    if (channelUrl != null) {
                        io.github.shoalapps.swordfish.ui.components.ChannelSubscribe(Sub(channelUrl, item.channelName, item.channelAvatar))
                    }
                }
            }
            item(key = "actions") {
              CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.onYouTube) item { LikePill(vm) }
                    if (item.onYouTube) item { io.github.shoalapps.swordfish.ui.components.DownloadButton(item) }
                    item { ActionChip(Icons.Rounded.Share, "Share") { shareVideo(context, io.github.shoalapps.swordfish.data.FeedFilter.shareUrl(item.id, item.url)) } }
                    item { ActionChip(Icons.Rounded.WatchLater, "Watch later") { AppGraph.saveToWatchLater(context, item) } }
                    if (item.onYouTube) item { io.github.shoalapps.swordfish.ui.components.SaveAudioButton(item) }
                    item { ActionChip(Icons.AutoMirrored.Rounded.PlaylistAdd, "Queue") { showQueue = true } }
                    if (vm.canListen) item { ActionChip(Icons.Rounded.Headphones, if (vm.listening) "Watch" else "Listen") { vm.toggleListening() } }
                    if (!item.isLive) item { ActionChip(Icons.Rounded.BookmarkBorder, "Moments") { showMoments = true } }
                    if (vm.captionTracks.isNotEmpty()) item { ActionChip(Icons.AutoMirrored.Rounded.Subject, "Transcript") { showTranscript = true } }
                    item { ActionChip(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") { showPlaylist = true } }
                }
              }
            }
            if (!settings.hideComments && item.onYouTube) item(key = "comments") {
                CommentsTeaser(vm.comments) { showComments = true }
            }
        }
        when {
            // Errors show on the video itself (VideoSurface).
            vm.error != null -> Unit
            vm.loading || vm.describing -> item(key = "load") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(56.dp))
                }
            }
        }
        if (includeRelated && !settings.hideRelated) itemsIndexed(vm.related, key = { _, v -> "r" + v.id }) { i, v ->
            VideoCard(
                v,
                onClick = { vm.open(v) },
                onChannel = onChannel,
                modifier = Modifier.animateItem().staggeredReveal(i),
                suggested = true,
            )
        }
    }

}

/** Like and dislike as a Material 3 Expressive connected toggle-button group. */
@Composable
private fun LikePill(vm: PlayerViewModel) {
    val context = LocalContext.current
    val likes = vm.info?.likeCount?.takeIf { it >= 0 } ?: vm.votes?.likes
    val dislikes = vm.votes?.dislikes
    Row(horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween)) {
        RateToggle(
            checked = vm.rating == Rating.LIKE,
            icon = if (vm.rating == Rating.LIKE) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
            label = likes?.let(::formatCount).orEmpty(),
            description = "Like",
            shapes = androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShapes(),
        ) { if (!vm.rate(Rating.LIKE)) toast(context, "Sign in to save likes to YouTube") }
        RateToggle(
            checked = vm.rating == Rating.DISLIKE,
            icon = if (vm.rating == Rating.DISLIKE) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
            label = dislikes?.let(::formatCount).orEmpty(),
            description = "Dislike",
            shapes = androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes(),
        ) { if (!vm.rate(Rating.DISLIKE)) toast(context, "Sign in to save dislikes to YouTube") }
    }
}

/** One half of the like/dislike group: the thumb pops when you tap it. */
@Composable
private fun RateToggle(
    checked: Boolean,
    icon: ImageVector,
    label: String,
    description: String,
    shapes: androidx.compose.material3.ToggleButtonShapes,
    onClick: () -> Unit,
) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (checked) {
            pop.animateTo(1.35f, tween(110))
            pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
        }
    }
    androidx.compose.material3.ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = shapes,
        colors = androidx.compose.material3.ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = Modifier.height(36.dp),
    ) {
        Icon(icon, description, Modifier.size(20.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value })
        AnimatedContent(label, label = "count") { text ->
            if (text.isNotEmpty()) {
                Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun ActionChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 10.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chip")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        interactionSource = source,
        modifier = Modifier.height(36.dp).pressScale(source, 0.94f),
    ) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun CommentsTeaser(thread: CommentThread, onOpen: () -> Unit) {
    val first = thread.comments.firstOrNull()
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(12.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Comments", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    thread.count?.let { formatCount(it.toLong()) }.orEmpty(),
                    localise = false,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp).weight(1f),
                )
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                first != null -> Row(Modifier.padding(top = 8.dp)) {
                    Avatar(first.avatar, 28.dp)
                    val plain = remember(first.html) {
                        runCatching { AnnotatedString.fromHtml(first.html).text }.getOrDefault(first.html)
                    }
                    Text(
                        plain,
                        localise = false,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
                thread.loading -> Text(
                    "Loading comments…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                thread.error != null -> Text(
                    thread.error!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                else -> Text(
                    "No comments available",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun DescriptionPanel(vm: PlayerViewModel, onLink: (String) -> Unit, modifier: Modifier, onDismiss: () -> Unit) {
    val item = vm.current ?: return
    val info = vm.info
    val text = rememberHtml(info?.description?.content, onLink)
    Column(modifier.fillMaxWidth()) {
        PanelHeader("Description", onDismiss)
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Text(
                    rememberBranding(item)?.title ?: item.title,
                    localise = false,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                val words = rememberVideoWords()
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    (info?.likeCount?.takeIf { it >= 0 } ?: vm.votes?.likes)?.let { Stat(words.count(it), "Likes") }
                    (info?.viewCount?.takeIf { it >= 0 }?.let(words::count) ?: item.viewsText?.substringBefore(" "))?.let { Stat(it, "Views") }
                    val epoch = info?.let { i -> runCatching { i.uploadDate?.offsetDateTime()?.toEpochSecond() }.getOrNull() } ?: item.uploadedEpoch
                    Stat(epoch?.let(words::date) ?: words.uploaded(item) ?: "–", "Uploaded")
                }
                if (text.isNotBlank()) Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                }
                if (vm.chapters.isNotEmpty()) {
                    Text(
                        "Chapters",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
                    )
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(vm.chapters) { i, c ->
                            Column(
                                Modifier
                                    .width(150.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { vm.seekTo(c.startMs) }
                                    .background(
                                        if (i == vm.chapterIndex) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                    )
                                    .padding(4.dp),
                            ) {
                                AsyncImage(
                                    model = c.thumbnail ?: item.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)),
                                )
                                Text(c.title, localise = false, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                                Text(formatDuration(c.startMs / 1000), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Title and close button at the top of the comments and description panels. */
@Composable
internal fun PanelHeader(title: String, onClose: () -> Unit, count: String? = null) {
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
            Text(
                count.orEmpty(),
                localise = false,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close $title".lowercase().replaceFirstChar { it.uppercase() }) }
        }
        HorizontalDivider()
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, localise = false, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A non-modal snackbar shared by the phone, wide and full-screen player layouts. */
@Composable
private fun ResumeSnackbar(vm: PlayerViewModel, wide: Boolean, bottomBarVisible: Boolean) {
    val host = remember { androidx.compose.material3.SnackbarHostState() }
    val notice = vm.resumeNotice
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        val result = host.showSnackbar(
            message = "Resumed at ${formatDuration(notice.positionMs / 1000)}",
            actionLabel = "Start over",
            duration = androidx.compose.material3.SnackbarDuration.Short,
        )
        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.startOver(notice.videoId)
        vm.dismissResumeNotice(notice)
    }
    // It is a window of its own and takes every touch on it, so it stays clear of the small player:
    // above it on a phone, and at the other side of the screen from it on a tablet.
    val small by remember { derivedStateOf { vm.expand.value < 0.5f } }
    val density = LocalDensity.current
    // Measured here, because the insets don't reach inside the message's window.
    val navBottom = WindowInsets.navigationBars.getBottom(density)
    val miniPlayer = with(density) { (MiniHeight + 8.dp + if (bottomBarVisible) NavBarHeight else 0.dp).roundToPx() }
    if (notice != null) androidx.compose.ui.window.Popup(
        alignment = if (small && wide) Alignment.BottomStart else Alignment.BottomCenter,
        offset = IntOffset(0, -navBottom - if (small && !wide) miniPlayer else 0),
    ) {
        androidx.compose.material3.SnackbarHost(host, Modifier.padding(16.dp))
    }
}
