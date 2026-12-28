package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtherSitesTest {
    @Test fun linksFromEachSiteAreRecognised() {
        val dailymotion = SiteLink(OtherSite.DAILYMOTION, "x8u4owg")
        listOf(
            "https://www.dailymotion.com/video/x8u4owg", "https://dai.ly/x8u4owg", "https://www.dailymotion.com/video/x8u4owg_otters_animals?start=5",
            "https://geo.dailymotion.com/player.html?video=x8u4owg", "https://www.dailymotion.com/embed/video/x8u4owg",
        ).forEach { assertEquals(it, dailymotion, SiteLink.of(it)) }
        listOf(
            "https://vimeo.com/76979871", "https://player.vimeo.com/video/76979871", "https://vimeo.com/channels/staffpicks/76979871",
            "https://vimeo.com/groups/otters/videos/76979871",
        ).forEach { assertEquals(it, SiteLink(OtherSite.VIMEO, "76979871"), SiteLink.of(it)) }
        assertEquals(SiteLink(OtherSite.BILIBILI, "BV1GJ411x7h7"), SiteLink.of("https://www.bilibili.com/video/BV1GJ411x7h7/?p=1"))
    }

    @Test fun anUnlistedVimeoLinkKeepsItsSecondPart() {
        val link = SiteLink.of("https://vimeo.com/76979871/8272103f6e")!!
        assertEquals("8272103f6e", link.key)
        assertEquals(link, SiteLink.of(link.page))
        assertEquals(link, SiteLink.of("https://player.vimeo.com/video/76979871?h=8272103f6e"))
        assertTrue(link.player.endsWith("&h=8272103f6e"))
        assertTrue(link.embed.contains("src=\"https://player.vimeo.com/video/76979871?dnt=1&amp;h=8272103f6e\""))
    }

    @Test fun otherAddressesAreLeftAlone() {
        listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "https://vimeo.com/features", "https://vimeo.com/showcase/1234567", "https://vimeo.com/ondemand/otters/76979871",
            "https://vimeo.com/event/1234567", "https://www.dailymotion.com/otters", "https://evil.example/video/x8u4owg", "https://notvimeo.com/76979871",
            "https://www.bilibili.com/video/", "https://www.dailymotion.com/video/x8u%26autoplay", "not a link",
        ).forEach { assertNull(it, SiteLink.of(it)) }
        assertTrue(SiteLink.isShortened("https://b23.tv/abc123"))
        assertFalse(SiteLink.isShortened("https://b23.tv.evil.example/abc123"))
    }

    @Test fun searchLeavesOutWhatMayNotBePlayedElsewhere() {
        val page = OtherSites.readSearch("""{"page":1,"has_more":true,"list":[
            {"id":"x8u4owg","title":"Otters","duration":75,"owner.screenname":"River","thumbnail_360_url":"https://s1.dmcdn.net/v/a/x360","allow_embed":true,"private":false},
            {"id":"x3i934w","title":"Not for other apps","duration":75,"owner.screenname":"News","allow_embed":false,"private":false},
            {"id":"x3i934v","title":"Private","allow_embed":true,"private":true},
            {"title":"No id","allow_embed":true},7]}""")
        assertEquals(
            listOf(SiteVideo(SiteLink(OtherSite.DAILYMOTION, "x8u4owg"), "Otters", "River", "https://s1.dmcdn.net/v/a/x360", 75)), page.videos,
        )
        assertTrue(page.more)
        assertEquals(SitePage(emptyList(), false), OtherSites.readSearch("""{"list":[]}"""))
    }
}
