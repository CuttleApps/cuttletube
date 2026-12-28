@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.Addresses
import io.github.shoalapps.swordfish.data.SiteLink
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.openExternal

/** A video from another site, in that site's own player. */
@Composable
fun SitePlayerScreen(link: SiteLink, title: String, by: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val tallest = (LocalConfiguration.current.screenHeightDp * 0.7f).dp
    var failed by remember(link) { mutableStateOf(false) }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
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
        Column(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()).verticalScroll(rememberScrollState())
                .padding(bottom = LocalBottomPadding.current),
        ) {
            if (failed) ErrorState("This video couldn't be opened. Check your connection, then try again.", { failed = false })
            else Box(Modifier.fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
                SitePlayer(link, { failed = true }, Modifier.heightIn(max = tallest).aspectRatio(16f / 9f).testTag("sitePlayer"))
            }
            Column(Modifier.padding(16.dp)) {
                if (title.isNotBlank()) Text(title, localise = false, style = MaterialTheme.typography.titleLarge)
                if (by.isNotBlank()) Text(by, localise = false, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Text(
                    "This video needs the site's own player, which can show ads. Downloads, Listen and the queue don't work with it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SitePlayer(link: SiteLink, onFailed: () -> Unit, modifier: Modifier) {
    val activity = LocalContext.current as? Activity
    var fullScreen by remember { mutableStateOf<FullScreenView?>(null) }
    var web by remember { mutableStateOf<WebView?>(null) }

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

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    /** The player stays in its frame. A link tapped in it opens in the browser. */
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        if (request.hasGesture() && request.url.scheme == "https") openExternal(view.context, request.url.toString())
                        return true
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.url.toString() == link.player) onFailed()
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        if (activity == null || fullScreen != null) callback.onCustomViewHidden() else fullScreen = FullScreenView(view, callback)
                    }

                    override fun onHideCustomView() { fullScreen = null }
                }
                loadDataWithBaseURL(Addresses.WEBSITE, link.embed, "text/html", "utf-8", null)
                web = this
            }
        },
        onRelease = { it.stopLoading(); it.destroy() },
        modifier = modifier,
    )
}

/** What a page wants shown over the whole screen, and how to tell it that this has ended. */
private class FullScreenView(private val view: View, val callback: WebChromeClient.CustomViewCallback) {
    fun enter(activity: Activity) {
        view.setBackgroundColor(android.graphics.Color.BLACK)
        (activity.window.decorView as FrameLayout).addView(
            view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        WindowCompat.getInsetsController(activity.window, view).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun leave(activity: Activity) {
        (activity.window.decorView as FrameLayout).removeView(view)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }
}
