package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SitePlaybackTest {
    private val up = SitePlayback(up = true, length = 60.0)

    @Test fun readsWhatThePageAnswers() {
        val said = SitePlayback.read(""""{\"up\":true,\"going\":true,\"at\":3.5,\"length\":62,\"captions\":[{\"language\":\"en\",\"kind\":\"captions\",\"label\":\"English\"}],\"caption\":0,\"problem\":null,\"new\":1}"""")!!
        assertTrue(said.up && said.going)
        assertEquals(3.5, said.at, 0.0)
        assertEquals("English", said.captions.single().label)
        assertNull(said.problem)
        assertNull("the page isn't there yet", SitePlayback.read("null"))
        assertNull(SitePlayback.read(null))
    }

    @Test fun vimeosButtonsAreHiddenOnlyBehindOurs() {
        val link = SiteLink(OtherSite.VIMEO, "76979871", "0a1b2c3d")
        val ours = SitePlayback.page(link, true)
        assertTrue("https://player.vimeo.com/video/76979871?dnt=1&amp;h=0a1b2c3d&amp;controls=0" in ours)
        assertTrue("if(true)p.play()" in ours)
        val theirs = SitePlayback.page(link, false)
        assertFalse("controls=0" in theirs)
        assertTrue("if(false)p.play()" in theirs)
    }

    @Test fun aVideoThatPlaysKeepsOurButtons() {
        val watch = SiteWatch(0)
        assertEquals(SiteButtons.OURS, watch.judge(null, 1_000))
        assertEquals(SiteButtons.OURS, watch.judge(up.copy(going = true), 3_000))
        assertEquals(SiteButtons.OURS, watch.judge(up.copy(going = true, at = 1.0), 5_000))
        // Waiting for the network later on is no reason to change anything.
        assertEquals(SiteButtons.OURS, watch.judge(up.copy(going = true, at = 1.0, waiting = true), 500_000))
        watch.asked(false, 500_000)
        assertEquals(SiteButtons.OURS, watch.judge(up.copy(at = 1.0), 501_000))
        assertEquals(SiteButtons.OURS, watch.judge(up.copy(at = 1.0), 600_000))
    }

    @Test fun vimeosButtonsComeBackWhenOursDoNothing() {
        assertEquals("no answer", SiteButtons.THEIRS, SiteWatch(0).judge(null, 16_000))
        assertEquals("a problem", SiteButtons.THEIRS, SiteWatch(0).judge(up.copy(problem = "NotSupportedError"), 1_000))
        val ignored = SiteWatch(0).apply { asked(true, 1_000) }
        assertEquals(SiteButtons.OURS, ignored.judge(up, 5_000))
        assertEquals("ignored", SiteButtons.THEIRS, ignored.judge(up, 9_500))
        val stuck = SiteWatch(0)
        assertEquals(SiteButtons.OURS, stuck.judge(up.copy(going = true), 1_000))
        assertEquals("never starts", SiteButtons.THEIRS, stuck.judge(up.copy(going = true), 27_000))
    }

    @Test fun aPasswordCanTakeAsLongAsItLikes() {
        val watch = SiteWatch(0)
        assertEquals(SiteButtons.OURS, watch.judge(SitePlayback(waiting = true), 300_000))
        assertEquals(SiteButtons.OURS, watch.judge(up.copy(going = true), 301_000))
    }

    @Test fun aVideoKeptFromUsSaysSo() {
        assertEquals(SiteButtons.NONE, SiteWatch(0).judge(SitePlayback(problem = "PrivacyError"), 1_000))
    }
}
