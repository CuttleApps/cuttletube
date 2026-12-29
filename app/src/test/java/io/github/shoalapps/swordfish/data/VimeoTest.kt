package io.github.shoalapps.swordfish.data

import io.github.shoalapps.swordfish.player.Captions
import io.github.shoalapps.swordfish.player.SeekFrame
import io.github.shoalapps.swordfish.player.SeekFrames
import io.github.shoalapps.swordfish.player.StreamPicker
import io.github.shoalapps.swordfish.player.withTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VimeoTest {
    private val link = SiteLink(OtherSite.VIMEO, "22439234")
    private val streams = """"hls":{"default_cdn":"b","cdns":{"a":{"url":"https://a/all.m3u8"},"b":{"url":"https://b/all.m3u8","avc_url":"https://b/avc.m3u8"}}}"""

    /** The page around the settings has script before and after, and brackets inside words. */
    private fun page(video: String = "", request: String = "", files: String = streams, permission: String = "public") = """
        <html><script>window.playerConfig = {"video":{"id":22439234,"title":"The {Mountain} \"5}","duration":185,"embed_permission":"$permission",
        "owner":{"id":152184,"name":"TSO","img":"https://i.vimeocdn.com/portrait/1"},"thumbnail_url":"https://i.vimeocdn.com/video/1-d","spatial":0,"live_event":null$video},
        "request":{"files":{$files}$request}}; var more = {"x":1}</script></html>"""

    private fun refused(page: String) = assertThrows(VimeoOnly::class.java) { Vimeo.parse(link, page) }

    @Test fun anOpenVideoPlaysHere() {
        val info = Vimeo.parse(link, page(request = ""","text_tracks":[{"lang":"en","label":"English","url":"https://captions.vimeo.com/1.vtt"},{"lang":"en"}]"""))
        val video = info.toVideo()
        assertEquals("The {Mountain} \"5}", video.title)
        assertEquals("TSO", video.channelName)
        assertEquals(185L, video.durationSec)
        assertEquals("vimeo-22439234", video.id)
        assertEquals("https://vimeo.com/22439234", video.url)
        assertEquals("https://i.vimeocdn.com/video/1-d", video.thumbnail)
        assertEquals("https://vimeo.com/user152184", video.channelUrl)
        assertEquals("https://b/avc.m3u8", StreamPicker.pick(info, 1080).hls)
        assertEquals(listOf("https://captions.vimeo.com/1.vtt"), Captions.tracks(info).map { it.url })
    }

    @Test fun theSeekBarHasPictures() {
        val sheet = ""","thumb_preview":{"url":"https://sprites/1.webp","width":4260,"height":2880,"frame_width":426,"frame_height":240,"columns":10,"frames":120}"""
        val set = SeekFrames.of(Vimeo.parse(link, page(request = sheet)), metered = false)!!.sharp
        assertEquals(1541, set.everyMs)
        assertEquals(12, set.rows)
        // Too large to load as it is, so the drawing needs its real width.
        assertEquals(SeekFrame("https://sprites/1.webp", 426, 240, 426, 240, 4260), set.at(11 * 1541L))
        assertNull(SeekFrames.of(Vimeo.parse(link, page(request = ""","thumb_preview":{"url":"https://sprites/1.webp","frames":0}""")), metered = false))
        assertNull(SeekFrames.of(Vimeo.parse(link, page()), metered = false))
    }

    @Test fun videosKeptToVimeosPlayerAreLeftToIt() {
        assertEquals("the page still says what it's called", "TSO", refused(page(request = ""","drm":{"cdms":{}}""")).by)
        refused(page(permission = "whitelist"))
        refused(page(video = ""","live_event":{"id":1}"""))
        refused(page(video = ""","spatial":1"""))
        refused(page(files = ""))
        refused("<html>Password</html>")
        refused("<script>window.playerConfig = {\"video\":")
    }

    @Test fun aServerThatIsNotNamedIsStillFound() {
        val info = Vimeo.parse(link, page(files = """"hls":{"cdns":{"a":{"url":"https://a/all.m3u8"}}}"""))
        assertEquals("https://a/all.m3u8", info.hlsUrl)
    }

    @Test fun aFilmsQualityGoesByItsWidth() {
        assertEquals(1080, StreamPicker.qualityOf(1920, 800))
        assertEquals(1080, StreamPicker.qualityOf(1080, 1920))
        assertEquals(720, StreamPicker.qualityOf(1280, 720))
        assertEquals(960, StreamPicker.qualityOf(1280, 960))
    }

    @Test fun vimeoVideosStayApartFromYouTubes() {
        val here = VideoItem("https://vimeo.com/22439234/0a1b2c3d4e", "vimeo-22439234", "The Mountain", "TSO")
        assertEquals(here.id, videoIdOf(here.url))
        assertFalse(here.onYouTube)
        assertFalse(OfflineVideos.validId(here.id))
        assertTrue(Recommender.seeds(listOf(here), 1).isEmpty())
        assertEquals("https://vimeo.com/22439234#t=90s", withTimestamp("https://vimeo.com/22439234", 90))
        val file = LocalPlaylistCodec().decode(LocalPlaylistCodec().encode(listOf(LocalPlaylist("1", "Films", listOf(here)))))
        assertEquals("Films", file.playlists.single().name)
        assertTrue(file.playlists.single().items.isEmpty())
    }

    @Test fun aBackupKeepsVimeoVideos() {
        val video = VideoItem("https://vimeo.com/22439234", "vimeo-22439234", "The Mountain", "TSO", thumbnail = "https://i.vimeocdn.com/video/1-d")
        val saved = Backup(history = listOf(video), historyTimes = mapOf(video.id to 5L))
        val back = Backup.decode(saved.encode().decodeToString())
        assertEquals(listOf(video), back.history)
        assertEquals(mapOf(video.id to 5L), back.historyTimes)
        val hostile = Backup(history = listOf(video.copy(url = "https://evil.example/22439234"), video.copy(id = "vimeo-1")))
        assertTrue(Backup.decode(hostile.encode().decodeToString()).history.isEmpty())
    }
}
