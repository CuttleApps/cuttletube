package io.github.shoalapps.swordfish.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.size.Dimension
import coil3.size.Precision
import coil3.size.Size
import coil3.toBitmap
import io.github.shoalapps.swordfish.data.formatDuration
import io.github.shoalapps.swordfish.player.SeekFrame
import io.github.shoalapps.swordfish.player.SeekFrames

/** What you'd land on if you let go: a picture of that moment, its time and its chapter. */
@Composable
internal fun SeekPreview(frames: SeekFrames?, ms: Long, chapter: String?, maxPicture: Dp, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (frames != null) {
            val quick = frames.quick.at(ms)
            val sharp = frames.sharp.at(ms)
            val quickSheet = rememberSheet(quick)
            val sharpSheet = rememberSheet(sharp)
            // The longer side is the same for wide and upright videos.
            val longer = maxOf(sharp.width, sharp.height).toFloat()
            val shape = RoundedCornerShape(8.dp)
            Canvas(
                Modifier
                    .testTag("seekPreview")
                    .size(maxPicture * (sharp.width / longer), maxPicture * (sharp.height / longer))
                    .clip(shape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.7f), shape),
            ) {
                val (sheet, frame) = when {
                    sharpSheet != null && sharp.on(sharpSheet).fits(sharpSheet) -> sharpSheet to sharp.on(sharpSheet)
                    quickSheet != null && quick.on(quickSheet).fits(quickSheet) -> quickSheet to quick.on(quickSheet)
                    else -> return@Canvas
                }
                drawImage(
                    sheet,
                    srcOffset = IntOffset(frame.left, frame.top),
                    srcSize = IntSize(frame.width, frame.height),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
        Text(
            formatDuration(ms / 1000) + chapter?.takeIf { it.isNotBlank() }?.let { "  •  $it" }.orEmpty(),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 240.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/** The last sheet can be shorter than the others. */
private fun SeekFrame.fits(sheet: ImageBitmap) = left + width <= sheet.width && top + height <= sheet.height

/** Where the picture is on [sheet], which may have been loaded smaller than it is. */
private fun SeekFrame.on(sheet: ImageBitmap): SeekFrame {
    if (sheetWidth == 0) return this
    val by = sheet.width.toDouble() / sheetWidth
    return copy(left = (left * by).toInt(), top = (top * by).toInt(), width = (width * by).toInt(), height = (height * by).toInt())
}

/** The widest a sheet is loaded when it's too large to load as it is. */
private const val SHEET_WIDTH = 2_048

/** A sheet at its own size where possible, so the positions in it hold. Null until it arrives, or if it never does. */
@Composable
private fun rememberSheet(frame: SeekFrame): ImageBitmap? {
    val context = LocalContext.current
    val url = frame.sheet
    var sheet by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        val request = ImageRequest.Builder(context).data(url).size(if (frame.sheetWidth > 0) Size(Dimension(SHEET_WIDTH), Dimension.Undefined) else Size.ORIGINAL)
            .precision(Precision.EXACT).build()
        sheet = SingletonImageLoader.get(context).execute(request).image?.toBitmap()?.asImageBitmap()
    }
    return sheet
}
