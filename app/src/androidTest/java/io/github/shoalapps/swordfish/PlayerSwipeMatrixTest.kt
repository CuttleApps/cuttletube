package io.github.shoalapps.swordfish

import android.Manifest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.shoalapps.swordfish.data.Settings
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.player.PlayerHolder
import io.github.shoalapps.swordfish.ui.StartupState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Many kinds of swipe on the player, both ways, over a video that is playing.
 *
 * There is no Compose test rule here on purpose. The rule holds the app's frames back until the test asks
 * for them, so the player would stay still under the finger, and that is where these swipes went wrong.
 */
class PlayerSwipeMatrixTest {
    @get:Rule val permission: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS) else GrantPermissionRule.grant()

    /**
     * [dp] is how far the finger goes and [ms] how long it takes. It rests for [hold] ms before it moves
     * and for [rest] ms before it lifts, eases off when [slowing], and drifts sideways by [drift] of [dp].
     */
    private data class Swipe(
        val dp: Float, val ms: Long, val across: Float = 0.5f, val drift: Float = 0f,
        val slowing: Boolean = false, val hold: Long = 0, val rest: Long = 0, val staysPut: Boolean = false,
    )

    private val swipes = buildList {
        for (across in listOf(0.2f, 0.5f, 0.8f)) {
            add(Swipe(30f, 60, across))
            add(Swipe(40f, 120, across, slowing = true))
            add(Swipe(60f, 200, across, slowing = true, rest = 40))
            add(Swipe(150f, 150, across))
        }
        add(Swipe(40f, 100, hold = 300))
        add(Swipe(40f, 150, hold = 300, slowing = true, rest = 60))
        add(Swipe(45f, 250, slowing = true, rest = 110))
        add(Swipe(60f, 120, drift = 0.5f))
        add(Swipe(60f, 120, drift = -0.5f))
        add(Swipe(80f, 900))
        add(Swipe(200f, 1200, rest = 300))
        add(Swipe(350f, 700, slowing = true))
        add(Swipe(20f, 700, rest = 200, staysPut = true))
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val vm get() = PlayerHolder.viewModel
    private val video = VideoItem("https://www.youtube.com/watch?v=swipeswipe1", "swipeswipe1", "Swipe", "Test", durationSec = 120)
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val usualIdleTimeout = Configurator.getInstance().waitForIdleTimeout
    private var decor: View? = null
    private var density = 1f
    private var width = 0
    private var openY = 0f
    private var miniY = 0f
    private var travel = 1f
    @Volatile private var touches = 0

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun position() = onMain { vm.expand.value }

    private fun until(ms: Long, condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + ms
        while (SystemClock.uptimeMillis() < end) { if (condition()) return true; SystemClock.sleep(30) }
        return condition()
    }

    /** The player has come to rest at [place], rather than only passing it. */
    private fun restsAt(place: Float) = until(6_000) {
        abs(position() - place) < 0.005f && run { SystemClock.sleep(150); abs(position() - place) < 0.005f }
    }

    @Before fun playAVideo() {
        // A playing video is never idle, and UiAutomator would wait ten seconds for it each time.
        Configurator.getInstance().waitForIdleTimeout = 0
        val context = instrumentation.targetContext
        AppGraph.store.updateSettings { Settings() }
        val file = File(context.cacheDir, "swipe.mp4")
        instrumentation.context.assets.open("swipe.mp4").use { from -> file.outputStream().use { from.copyTo(it) } }
        AppGraph.offline.keep(video)
        AppGraph.offline.finish(video, file)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        until(20_000) { onMain { StartupState.opened } }
        device.wait(Until.findObject(By.text("No thanks")), 2_000)?.click()
        AppGraph.store.removeWatchPosition(video.id)
        onMain { vm.open(video) }
        assertTrue("the video plays (error: ${onMain { vm.error }})", until(20_000) { onMain { vm.isPlaying && vm.firstFrame && vm.error == null } })
        assertTrue("the player opened", restsAt(1f))
        scenario.onActivity { activity ->
            val root = activity.window.decorView
            decor = root
            density = activity.resources.displayMetrics.density
            width = root.width
            val bars = root.rootWindowInsets
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                top = bars.getInsets(WindowInsets.Type.statusBars()).top
                bottom = bars.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else @Suppress("DEPRECATION") { top = bars.systemWindowInsetTop; bottom = bars.systemWindowInsetBottom }
            // The sizes PlayerSheet uses: a 64 dp mini player, 8 dp above the 64 dp bar of tabs.
            travel = root.height - bottom - 136 * density
            miniY = travel + 32 * density
            openY = top + width * 9f / 32f
        }
        scenario.onActivity { activity ->
            // Counts what reaches the app, to tell a swipe the player got wrong from one it never had.
            val usual = activity.window.callback
            activity.window.callback = object : Window.Callback by usual {
                override fun dispatchTouchEvent(event: MotionEvent): Boolean { touches++; return usual.dispatchTouchEvent(event) }
            }
        }
        assumeTrue("only the phone layout", width < 600 * density)
        Log.i("SwipeMatrix", "screen ${width}px wide, density $density, travel $travel")
    }

    @After fun close() {
        Configurator.getInstance().waitForIdleTimeout = usualIdleTimeout
        if (::scenario.isInitialized) {
            onMain { vm.close() }
            scenario.close()
        }
        AppGraph.offline.remove(video.id)
    }

    /** What was going on when a swipe went wrong. */
    private fun scene(): String {
        val focus = device.executeShellCommand("dumpsys window").lines().filter { "mCurrentFocus" in it || "mObscuringWindow" in it }.joinToString { it.trim() }
        val words = runCatching { device.findObjects(By.textContains("")).mapNotNull { it.text }.filter { it.isNotBlank() }.take(12) }.getOrNull()
        return "touches $touches, error ${onMain { vm.error }}, $focus, on screen $words"
    }

    /** Sends a finger's touches every 11 ms, stamped with when they happened even if the app is behind. */
    private fun swipe(swipe: Swipe, down: Boolean, beforeLifting: () -> Unit = {}) {
        val x = width * swipe.across
        val y = if (down) openY else miniY
        val far = swipe.dp * density * if (down) 1 else -1
        touches = 0
        val began = SystemClock.uptimeMillis()
        fun touch(action: Int, at: Long, done: Float) {
            SystemClock.sleep((began + at - SystemClock.uptimeMillis()).coerceAtLeast(0))
            val event = MotionEvent.obtain(began, began + at, action, x + swipe.dp * density * swipe.drift * done, y + far * done, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.uiAutomation.injectInputEvent(event, false)
            event.recycle()
        }
        touch(MotionEvent.ACTION_DOWN, 0, 0f)
        var at = 11L
        while (at < swipe.ms) {
            val t = at.toFloat() / swipe.ms
            touch(MotionEvent.ACTION_MOVE, swipe.hold + at, if (swipe.slowing) sin(t * PI / 2).toFloat() else t)
            at += 11
        }
        touch(MotionEvent.ACTION_MOVE, swipe.hold + swipe.ms, 1f)
        if (swipe.rest > 0) SystemClock.sleep((began + swipe.hold + swipe.ms + swipe.rest - SystemClock.uptimeMillis()).coerceAtLeast(0))
        beforeLifting()
        touch(MotionEvent.ACTION_UP, swipe.hold + swipe.ms + swipe.rest + 5, 1f)
    }

    private fun startAt(place: Float) {
        onMain { vm.fullscreen = false; vm.showSheet(place) }
        assertTrue("the player got ready at $place", restsAt(place))
    }

    private fun tryAll() {
        val wrong = mutableListOf<String>()
        for (down in listOf(true, false)) for (kind in swipes) {
            val from = if (down) 1f else 0f
            startAt(from)
            swipe(kind, down)
            val goal = if (kind.staysPut) from else 1f - from
            val fine = restsAt(goal)
            Log.i("SwipeMatrix", "${if (fine) "ok  " else "FAIL"} ${if (down) "down" else "up  "} $kind")
            if (!fine) wrong += "${if (down) "down" else "up"} $kind stopped at ${position()}, full screen ${onMain { vm.fullscreen }}, ${scene()}".also { Log.i("SwipeMatrix", it) }
        }
        assertEquals("${wrong.size} of ${swipes.size * 2} swipes went wrong:\n" + wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun everyKindOfSwipe() = tryAll()

    /** A cheap phone draws late, so the app is kept busy for most of every frame. */
    @Test fun everyKindOfSwipeOnASlowPhone() {
        val main = Handler(Looper.getMainLooper())
        var on = true
        val busy = object : Runnable {
            override fun run() { if (on) { Thread.sleep(35); main.postDelayed(this, 12) } }
        }
        main.post(busy)
        try { tryAll() } finally { onMain { on = false } }
    }

    @Test fun thePlayerStaysUnderTheFinger() {
        for (round in 1..8) for (down in listOf(true, false)) {
            startAt(if (down) 1f else 0f)
            var held = 0f
            var scene = ""
            swipe(Swipe(300f, 900, rest = 400), down) {
                held = position()
                val hoped = 300 * density / travel
                if (abs(held - if (down) 1 - hoped else hoped) > 0.04f) scene = scene()
            }
            val gone = 300 * density / travel
            assertEquals("round $round, held ${if (down) "down" else "up"}, $scene", if (down) 1 - gone else gone, held, 0.04f)
            assertTrue(restsAt(if (down) 0f else 1f))
        }
    }

    /** Where the message's window ends on the screen. Asked in the app, because UiAutomator can take longer than the message lasts. */
    private fun messageBottom(): Int? = onMain {
        WindowInspector.getGlobalWindowViews().firstOrNull { it !== decor && it.height > 0 }
            ?.let { view -> IntArray(2).also(view::getLocationOnScreen)[1] + view.height }
    }

    /** "Resumed at" is a window of its own, and used to take every touch on the small player under it. */
    @Test fun theResumeMessageDoesNotBlockTheSmallPlayer() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        for (across in listOf(0.2f, 0.5f, 0.8f)) {
            // Shrunk at once rather than by a swipe, because the message only lasts four seconds.
            onMain {
                vm.close()
                AppGraph.store.recordWatchPosition(video, 60_000, 120_000)
                vm.open(video)
                vm.collapse()
            }
            // The window moves a moment after the message inside it has grown, so it may need a few frames.
            val smallTop = miniY - 32 * density
            var noticed = false
            val shows = until(10_000) { noticed = noticed || onMain { vm.resumeNotice != null }; messageBottom() != null }
            // Looking around takes longer than the message stays, so only when it's missing.
            if (!shows) throw AssertionError("the message didn't show at $across (asked for: $noticed, saved: ${AppGraph.store.watchPositions.value}, ${scene()})")
            val clear = until(2_000) { messageBottom()?.let { it <= smallTop + 2 } == true }
            Log.i("SwipeMatrix", "the message ends at ${messageBottom()}, the small player starts at $smallTop")
            assertTrue("the message ends at ${messageBottom()}, over the small player, which starts at $smallTop", clear)
            assertTrue("shrank", until(2_000) { position() < 0.005f })
            swipe(Swipe(60f, 120, across), down = false)
            assertTrue("opened, but stopped at ${position()}, ${scene()}", restsAt(1f))
        }
    }

    /** Shorts hides the mini player. It must come back the way it was left. */
    @Test fun aPlayerSwipedAwayStaysSmallAfterVisitingShorts() {
        swipe(Swipe(60f, 120), down = true)
        assertTrue("shrank", restsAt(0f))
        device.wait(Until.findObject(By.text("Shorts")), 5_000).click()
        SystemClock.sleep(1_500)
        device.wait(Until.findObject(By.text("Home")), 5_000).click()
        SystemClock.sleep(2_000)
        assertEquals("still small", 0f, position(), 0.01f)
    }
}
