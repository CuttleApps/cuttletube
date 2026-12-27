package io.github.shoalapps.swordfish

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.subtitle
import io.github.shoalapps.swordfish.ui.components.VideoWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** The line under every video, with Android's own words for numbers and dates. */
@RunWith(AndroidJUnit4::class)
class VideoWordsTest {
    private val video = VideoItem(
        url = "https://www.youtube.com/watch?v=aaaaaaaaaaa", id = "aaaaaaaaaaa", title = "A video", channelName = "Two Days ago",
        viewsText = "1.2M views", uploaded = "3 days ago",
    )
    private fun words(tag: String) = VideoWords(InstrumentationRegistry.getInstrumentation().targetContext, Locale.forLanguageTag(tag))
    /** Languages put different kinds of space between a number and its unit. */
    private fun line(tag: String, v: VideoItem = video) = words(tag).subtitle(v).replace(Regex("[\\u00a0\\u202f]"), " ")

    @Test fun englishStaysAsYouTubeWritesIt() {
        assertEquals("Two Days ago · 1.2M views · 3 days ago", line("en-GB"))
        assertEquals(video.subtitle(), line("en-GB"))
    }

    @Test fun otherLanguagesSayItTheirWay() {
        assertEquals("Two Days ago · 1,2 M vues · il y a 3 jours", line("fr"))
        assertTrue(line("de"), line("de").endsWith("Aufrufe · vor 3 Tagen"))
        assertTrue("one is not many: " + line("de", video.copy(uploaded = "1 day ago")), line("de", video.copy(uploaded = "1 day ago")).endsWith("vor 1 Tag"))
        assertTrue(line("fr", video.copy(uploaded = "Streamed 2 weeks ago")).endsWith("Diffusée il y a 2 semaines"))
    }

    @Test fun everyLanguageGetsItsOwnDate() {
        for (tag in listOf("ar", "hi", "th", "uk", "zh-TW")) assertFalse(line(tag), line(tag).endsWith(" ago"))
    }

    @Test fun wordsAlreadyInTheRightLanguageStay() {
        assertEquals("Two Days ago · 1,2 M vues · il y a 5 heures", line("fr", video.copy(viewsText = "1,2 M vues", uploaded = "il y a 5 heures")))
        assertEquals("Two Days ago · En direct", line("fr", video.copy(viewsText = null, isLive = true, uploaded = null)))
    }
}
