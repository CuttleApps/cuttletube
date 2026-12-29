package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VimeoCreatorsTest {
    private fun video(id: Int, more: String = "") = """{"id":$id,"title":"Swim $id","description":"One<br />Two","upload_date":"2019-05-17 09:32:53",
        "thumbnail_large":"https://i.vimeocdn.com/video/$id-d_640","user_id":152184,"user_name":"Otters","user_url":"https://vimeo.com/otters",
        "user_portrait_large":"https://i.vimeocdn.com/portrait/1_100x100","duration":41,"tags":"","embed_privacy":"anywhere"$more}"""

    @Test fun aVideoSaysWhoseItIsAndWhen() {
        val found = VimeoCreators.readDetails("[${video(336812686)}]")!!
        assertEquals("One<br />Two", found.description)
        assertEquals("vimeo-336812686", found.video.id)
        assertEquals("https://vimeo.com/user152184", found.video.channelUrl)
        assertEquals("New York's time", "2019-05-17T13:32:53Z", found.video.uploaded)
        assertEquals(-1L, found.video.views)
        assertEquals(-1L, found.likes)
        val counted = VimeoCreators.readDetails("[${video(336812686, ""","stats_number_of_plays":12,"stats_number_of_likes":3""")}]")!!
        assertEquals(12L, counted.video.views)
        assertEquals(3L, counted.likes)
        assertNull(VimeoCreators.readDetails("<html>"))
        assertNull(VimeoCreators.readDetails(null))
    }

    @Test fun aCreatorHasOneTabAndOneAddress() {
        val d = VimeoCreators.readChannel("""{"id":152184,"display_name":"Otters","bio":"We swim.<br />Daily.","portrait_huge":"https://i.vimeocdn.com/portrait/1_300x300"}""")!!
        assertEquals("https://vimeo.com/user152184", d.url)
        assertEquals("We swim.Daily.", d.description)
        assertEquals(setOf(ChannelTab.VIDEOS), d.tabs.keys)
        assertTrue(VimeoCreators.has(d.url))
        assertFalse(VimeoCreators.has("https://vimeo.com/user152184/videos"))
    }

    @Test fun listsGoOnForThreePages() {
        val full = (0 until 20).joinToString(",", "[", "]") { video(100_000 + it) }
        assertEquals("2", VimeoCreators.readVideos(full, 1).next?.url)
        assertEquals(20, VimeoCreators.readVideos(full, 1).videos.size)
        assertNull(VimeoCreators.readVideos(full, 3).next)
        assertNull(VimeoCreators.readVideos("[${video(100_001)}]", 1).next)
        listOf("nowhere", "approved").forEach {
            assertTrue(it, VimeoCreators.readVideos("[${video(100_001).replace("anywhere", it)}]", 1).videos.isEmpty())
        }
        assertThrows(IllegalStateException::class.java) { VimeoCreators.readVideos("<html>", 1) }
    }

    @Test fun peopleAreToldFromVimeosOwnPages() {
        assertEquals("staff", VimeoCreators.nameIn("https://vimeo.com/staff"))
        assertEquals("staff", VimeoCreators.nameIn("https://www.vimeo.com/staff/videos?x=1"))
        assertEquals("user152184", VimeoCreators.nameIn("https://vimeo.com/user152184"))
        listOf("https://vimeo.com/76979871", "https://vimeo.com/watch", "https://vimeo.com/channels/staffpicks", "https://vimeo.com/", "https://evil.example/staff")
            .forEach { assertNull(it, VimeoCreators.nameIn(it)) }
    }

    @Test fun staffPicksComeAfterEveryFifthVideo() {
        fun v(id: String) = VideoItem("u$id", id, id, "")
        val (woven, left) = Recommender.weave((1..11).map { v("$it") }, listOf(v("a"), v("b"), v("c")))
        assertEquals(listOf("1", "2", "3", "4", "5", "a", "6", "7", "8", "9", "10", "b", "11"), woven.map { it.id })
        assertEquals(listOf("c"), left.map { it.id })
        assertEquals(11, Recommender.weave((1..11).map { v("$it") }, emptyList()).first.size)
    }

    @Test fun vimeosVideosFindTheirPlaceInYouTubesFeed() {
        val now = 1_000_000_000L
        fun v(id: String, uploaded: String? = null, at: Long? = null) = VideoItem("u$id", id, id, "", uploaded = uploaded, uploadedEpoch = at)
        val feed = listOf(v("new", "2 hours ago"), v("unknown"), v("old", "3 days ago"))
        val mixed = feed.withByDate(listOf(v("oldest", at = now - 9 * 86_400), v("newest", at = now - 60), v("middle", at = now - 86_400)), now)
        assertEquals(listOf("newest", "new", "unknown", "middle", "old", "oldest"), mixed.map { it.id })
    }
}
