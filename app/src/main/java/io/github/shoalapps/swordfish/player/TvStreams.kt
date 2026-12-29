@file:OptIn(UnstableApi::class)

package io.github.shoalapps.swordfish.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceInputStream
import androidx.media3.datasource.DataSpec
import io.github.shoalapps.common.player.cast.CastBytes
import io.github.shoalapps.common.player.cast.CastFile
import io.github.shoalapps.common.player.cast.CastSource
import io.github.shoalapps.common.player.cast.PhoneFile
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.NewPipeDownloader
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File

/** What of a video goes to a TV. Every Chromecast and AirPlay TV plays H.264 with AAC, and few play more. */
object TvStreams {
    private const val MOST = 1080
    private const val HLS = "application/vnd.apple.mpegurl"

    fun file(file: File): CastSource = CastSource.File(PhoneFile(AppGraph.app, Uri.fromFile(file)), "video/mp4")

    fun of(info: StreamInfo, quality: Int, audioTrackId: String?): CastSource? {
        val whole = StreamPicker.pick(info, quality, audioTrackId)
        whole.hls?.let { return CastSource.Web(it, HLS, mapOf("User-Agent" to NewPipeDownloader.USER_AGENT)) }
        val most = minOf(quality, MOST)
        fun fits(height: Int) = if (height <= most) height else -height
        val pictures = info.videoOnlyStreams.filter {
            it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.format == MediaFormat.MPEG_4 && it.codec.orEmpty().startsWith("avc1")
        }
        val picture = pictures.maxWithOrNull(compareBy({ fits(StreamPicker.heightOf(it)) }, { it.fps }))
        // The same choice of language as on the phone, in the one format that goes with it.
        val sounds = info.audioStreams.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.format == MediaFormat.M4A }
        val language = whole.audio?.let(StreamPicker::audioId)
        val sound = sounds.filter { StreamPicker.audioId(it) == language }.ifEmpty { sounds }.maxByOrNull { it.averageBitrate }
        if (picture != null && sound != null) return CastSource.Together(StreamFile(picture.content), StreamFile(sound.content))
        val both = info.videoStreams.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.format == MediaFormat.MPEG_4 }
            .maxByOrNull { fits(StreamPicker.heightOf(it)) } ?: return null
        return CastSource.File(StreamFile(both.content), "video/mp4")
    }
}

/** A stream from YouTube, asked for the way its servers want it, which a TV couldn't do. */
internal class StreamFile(private val url: String, private val sources: DataSource.Factory = YtDataSource.Factory()) : CastFile {
    override fun open(from: Long, to: Long?): CastBytes {
        val uri = Uri.parse(url)
        // YouTube puts the size in the address.
        val total = uri.getQueryParameter("clen")?.toLongOrNull()
        val last = listOfNotNull(to, total?.minus(1)).minOrNull()
        val length = last?.let { (it - from + 1).coerceAtLeast(0) }
        val stream = DataSourceInputStream(sources.createDataSource(), DataSpec(uri, from, length ?: C.LENGTH_UNSET.toLong()))
        try { stream.open() } catch (e: Exception) { stream.close(); throw e }
        return CastBytes(stream, total, length)
    }
}
