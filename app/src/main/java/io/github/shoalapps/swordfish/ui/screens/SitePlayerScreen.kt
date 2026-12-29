@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.shoalapps.common.expressive.CookieAvatar
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.Addresses
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.FeedFilter
import io.github.shoalapps.swordfish.data.OtherSite
import io.github.shoalapps.swordfish.data.SiteButtons
import io.github.shoalapps.swordfish.data.SiteLink
import io.github.shoalapps.swordfish.data.SitePlayback
import io.github.shoalapps.swordfish.data.SiteWatch
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.VimeoCreators
import io.github.shoalapps.swordfish.data.VimeoDetails
import io.github.shoalapps.swordfish.ui.components.ChannelSubscribe
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.VideoRow
import io.github.shoalapps.swordfish.ui.components.openExternal
import io.github.shoalapps.swordfish.ui.player.SiteActions
import io.github.shoalapps.swordfish.ui.player.SiteControls
import io.github.shoalapps.swordfish.ui.player.rememberHtml
import io.github.shoalapps.swordfish.ui.player.swipeDownToExit
import kotlinx.coroutines.delay

/** A video from another site, in that site's own player. Where it lets us, that only shows the picture, and the buttons are ours. */
@Composable
fun SitePlayerScreen(
    link: SiteLink, title: String, by: String, onBack: () -> Unit, onChannel: (String) -> Unit = {}, onVideo: (VideoItem) -> Unit = {},
) {
    val context = LocalContext.current
    var details by remember(link) { mutableStateOf<VimeoDetails?>(null) }
    var more by remember(link) { mutableStateOf<List<VideoItem>>(emptyList()) }
    if (link.site == OtherSite.VIMEO) LaunchedEffect(link) {
        val found = VimeoCreators.details(AppGraph.http, link)
        details = found
        AppGraph.store.addHistory(found?.video ?: VideoItem(link.page, link.videoId, title, by))
        if (found != null) more = FeedFilter.apply(runCatching { AppGraph.repo.moreFrom(found.video) }.getOrDefault(emptyList()))
    }
    val tallest = (LocalConfiguration.current.screenHeightDp * 0.7f).dp
    var failed by remember(link) { mutableStateOf(false) }
    var buttons by remember(link) { mutableStateOf(if (link.site == OtherSite.VIMEO) SiteButtons.OURS else SiteButtons.THEIRS) }
    var wide by remember { mutableStateOf(false) }
    val full = wide && !failed && buttons == SiteButtons.OURS
    val activity = context as? Activity
    DisposableEffect(full) {
        if (full) activity?.fillScreen()
        onDispose { if (full) activity?.leaveFullScreen() }
    }
    BackHandler(full) { wide = false }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!full) TopAppBar(
                title = { Text(link.site.label, localise = false) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link.page)
                        context.startActivity(Intent.createChooser(share, null))
                    }) { Icon(Icons.Rounded.Share, "Share") }
                    IconButton(onClick = { openExternal(context, link.page) }) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open in browser") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(top = if (full) 0.dp else pad.calculateTopPadding())) {
            if (failed) ErrorState("This video couldn't be opened. Check your connection, then try again.", { failed = false })
            else if (buttons == SiteButtons.NONE) ErrorState("This video can't be played here.", { buttons = SiteButtons.OURS }) {
                TextButton(onClick = { openExternal(context, link.page) }) { Text("Open in browser") }
            } else Box(
                Modifier.fillMaxWidth().then(if (full) Modifier.weight(1f).swipeDownToExit { wide = false } else Modifier).background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                // A page can't change hands: the other buttons need it loaded again.
                key(buttons) {
                    SitePlayer(
                        link, buttons == SiteButtons.OURS, full, { failed = true },
                        onButtons = { buttons = it }, onWide = { wide = !wide },
                        if (full) Modifier.fillMaxSize() else Modifier.heightIn(max = tallest).aspectRatio(16f / 9f),
                    )
                }
            }
            if (!full) LazyColumn(contentPadding = PaddingValues(bottom = LocalBottomPadding.current)) {
                val video = details?.video
                item {
                    Column(Modifier.padding(16.dp)) {
                        val name = title.ifBlank { video?.title.orEmpty() }
                        if (name.isNotBlank()) Text(name, localise = false, style = MaterialTheme.typography.titleLarge)
                        val creator = video?.channelUrl
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = creator != null) { creator?.let(onChannel) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val who = by.ifBlank { video?.channelName.orEmpty() }
                            if (video?.channelAvatar != null) CookieAvatar(video.channelAvatar, 36.dp)
                            Text(who, localise = false, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                            if (creator != null) ChannelSubscribe(Sub(creator, who, video.channelAvatar))
                        }
                        val words = rememberHtml(details?.description) { openExternal(context, it) }
                        if (words.isNotBlank()) Text(words, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "This video needs the site's own player, which can show ads. Downloads, Listen and the queue don't work with it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                }
                items(more, key = { it.id }) { VideoRow(it, { onVideo(it) }) }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SitePlayer(
    link: SiteLink, ours: Boolean, full: Boolean, onFailed: () -> Unit, onButtons: (SiteButtons) -> Unit, onWide: () -> Unit, modifier: Modifier,
) {
    val activity = LocalContext.current as? Activity
    var fullScreen by remember { mutableStateOf<FullScreenView?>(null) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var state by remember { mutableStateOf<SitePlayback?>(null) }
    val watch = remember { SiteWatch(SystemClock.elapsedRealtime()) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, web) {
        // The sites' players have no sound-only mode, so they stop when the app leaves the screen.
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) web?.onPause() else if (event == Lifecycle.Event.ON_START) web?.onResume()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(fullScreen) {
        val shown = fullScreen
        if (shown != null && activity != null) shown.enter(activity)
        onDispose { if (shown != null && activity != null) shown.leave(activity) }
    }
    BackHandler(fullScreen != null) { fullScreen?.callback?.onCustomViewHidden(); fullScreen = null }
    if (link.site == OtherSite.VIMEO) LaunchedEffect(web, lifecycle) {
        val page = web ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(250)
                // Asked for rather than sent, so the page is given no way into the app.
                page.evaluateJavascript("JSON.stringify(window.s||null)") { answer ->
                    val said = SitePlayback.read(answer)
                    if (said != null) {
                        if (said.at > 0 && (state?.at ?: 0.0) == 0.0) Log.i("SitePlayer", "It plays")
                        state = said
                    }
                    val problem = said?.problem
                    if (ours) {
                        val verdict = watch.judge(said, SystemClock.elapsedRealtime())
                        if (verdict != SiteButtons.OURS) {
                            Log.i("SitePlayer", "Our buttons gave way: ${problem ?: "no answer"}")
                            onButtons(verdict)
                        }
                    } else if (problem != null && problem != SitePlayback.NO_CONTROLS) {
                        // Vimeo's own buttons have been tried too, so there is nothing left to try.
                        Log.i("SitePlayer", "It can't be played here: $problem")
                        onButtons(SiteButtons.NONE)
                    }
                }
            }
        }
    }

    Box(modifier) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    // Our buttons aren't part of the page, so it can't tell that they were tapped.
                    settings.mediaPlaybackRequiresUserGesture = !ours
                    webViewClient = object : WebViewClient() {
                        /** The player stays in its frame. A link tapped in it opens in the browser. */
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            if (request.hasGesture() && request.url.scheme == "https") openExternal(view.context, request.url.toString())
                            return true
                        }

                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.url.toString().startsWith(link.player)) onFailed()
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                            if (activity == null || fullScreen != null) callback.onCustomViewHidden() else fullScreen = FullScreenView(view, callback)
                        }

                        override fun onHideCustomView() { fullScreen = null }

                        /** Copy-protected videos ask to use the phone's own protection. Vimeo gets that and nothing else, and no other site does. */
                        override fun onPermissionRequest(request: PermissionRequest) {
                            val protection = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                            if (link.site == OtherSite.VIMEO && request.origin.scheme == "https" && request.origin.host == "player.vimeo.com" &&
                                protection in request.resources
                            ) request.grant(arrayOf(protection)) else request.deny()
                        }
                    }
                    loadDataWithBaseURL(Addresses.WEBSITE, if (link.site == OtherSite.VIMEO) SitePlayback.page(link, ours) else link.embed, "text/html", "utf-8", null)
                    web = this
                }
            },
            onRelease = { it.stopLoading(); it.destroy() },
            modifier = Modifier.fillMaxSize().testTag("sitePlayer"),
        )
        // Not before the video is up: the page may have a question for you, such as a password.
        val shown = state?.takeIf { ours && it.up } ?: return@Box
        fun tell(what: String) { web?.evaluateJavascript("$what.catch(no)", null) }
        SiteControls(
            shown, full,
            SiteActions(
                play = { go -> watch.asked(go, SystemClock.elapsedRealtime()); tell(if (go) "p.play()" else "p.pause()") },
                seek = { to -> state = state?.copy(at = to); tell("p.setCurrentTime($to)") },
                speed = { tell("p.setPlaybackRate($it)") },
                captions = { i ->
                    if (i == null) tell("p.disableTextTrack().then(function(){s.caption=-1})")
                    else tell("p.enableTextTrack(s.captions[$i].language,s.captions[$i].kind).then(function(){s.caption=$i})")
                },
                fullScreen = onWide,
            ),
        )
    }
}

private fun Activity.fillScreen() {
    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    WindowCompat.getInsetsController(window, window.decorView).run {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.systemBars())
    }
}

private fun Activity.leaveFullScreen() {
    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
}

/** What a page wants shown over the whole screen, and how to tell it that this has ended. */
private class FullScreenView(private val view: View, val callback: WebChromeClient.CustomViewCallback) {
    fun enter(activity: Activity) {
        view.setBackgroundColor(android.graphics.Color.BLACK)
        (activity.window.decorView as FrameLayout).addView(
            view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        activity.fillScreen()
    }

    fun leave(activity: Activity) {
        (activity.window.decorView as FrameLayout).removeView(view)
        activity.leaveFullScreen()
    }
}
