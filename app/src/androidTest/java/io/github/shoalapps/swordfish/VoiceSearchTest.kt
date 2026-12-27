package io.github.shoalapps.swordfish

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.speech.RecognizerIntent
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shoalapps.swordfish.ui.components.VoiceSearch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

/** The search bar's microphone, with a stand-in for the phone's voice app. */
class VoiceSearchTest : TubeTest() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var voiceApp: Instrumentation.ActivityMonitor? = null

    @Before fun pretendThereIsAVoiceApp() { VoiceSearch.pretendAvailable = true }

    @After fun putThingsBack() {
        VoiceSearch.pretendAvailable = false
        voiceApp?.let(instrumentation::removeMonitor)
    }

    private fun answer(code: Int, vararg words: String) {
        voiceApp?.let(instrumentation::removeMonitor)
        val data = Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(*words))
        voiceApp = instrumentation.addMonitor(
            IntentFilter(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), Instrumentation.ActivityResult(code, data), true)
    }

    @Test fun whatYouSayIsSearchedFor() {
        compose.onNodeWithContentDescription("Search").performClick()

        answer(Activity.RESULT_CANCELED, "not this")
        compose.onNodeWithContentDescription("Search by voice").performClick()
        compose.waitForIdle()
        assertFalse("closing the voice app searches for nothing", "not this" in AppGraph.store.searches.value)

        answer(Activity.RESULT_OK, " cuttlefish colours ", "cuttlefish collars")
        compose.onNodeWithContentDescription("Search by voice").performClick()
        compose.waitUntil(10_000) { AppGraph.store.searches.value.isNotEmpty() }
        assertEquals("cuttlefish colours", AppGraph.store.searches.value.first())
        compose.onNodeWithContentDescription("Clear").assertExists()
    }
}
