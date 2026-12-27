package io.github.shoalapps.swordfish.ui.components

import android.content.Context
import android.icu.text.CompactDecimalFormat
import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.agoParts
import io.github.shoalapps.swordfish.data.formatCount
import io.github.shoalapps.swordfish.data.fullDate
import io.github.shoalapps.swordfish.data.parseCount
import io.github.shoalapps.swordfish.data.uploadedText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * View counts and dates in the app's language. Android knows how each language shortens numbers and says
 * "3 days ago", plurals included, which a list of phrases can't. English keeps YouTube's own wording.
 */
class VideoWords(private val context: Context, private val locale: Locale) {
    private val english = locale.language == "en"
    private fun translate(text: String) = AppLanguage.translate(context, text, locale.toLanguageTag())

    fun count(n: Long): String =
        if (english || n < 0) formatCount(n)
        else CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(n)

    /** "1.2M views", from the number or from YouTube's English text. Text already in another language stays. */
    fun views(item: VideoItem): String? {
        val ready = item.viewsText?.takeIf { it.isNotBlank() }
        val n = if (ready == null) item.views else ready.removeSuffix(" views").takeIf { it != ready }?.let(::parseCount) ?: -1
        return when {
            english && ready != null -> ready
            n >= 0 -> translate("${count(n)} views")
            ready != null -> ready
            item.isLive -> translate("Live")
            else -> null
        }
    }

    /** "3 days ago". Takes English; words in another language come back as they are. */
    fun ago(text: String): String {
        if (english) return text
        val words = RelativeDateTimeFormatter.getInstance(ULocale.forLocale(locale))
        if (text == "just now") return words.format(RelativeDateTimeFormatter.Direction.PLAIN, RelativeDateTimeFormatter.AbsoluteUnit.NOW)
        val (n, unit) = agoParts(text) ?: return text
        val said = words.format(n.toDouble(), RelativeDateTimeFormatter.Direction.LAST, when (unit) {
            "second" -> RelativeDateTimeFormatter.RelativeUnit.SECONDS
            "minute" -> RelativeDateTimeFormatter.RelativeUnit.MINUTES
            "hour" -> RelativeDateTimeFormatter.RelativeUnit.HOURS
            "day" -> RelativeDateTimeFormatter.RelativeUnit.DAYS
            "week" -> RelativeDateTimeFormatter.RelativeUnit.WEEKS
            "month" -> RelativeDateTimeFormatter.RelativeUnit.MONTHS
            else -> RelativeDateTimeFormatter.RelativeUnit.YEARS
        })
        // Without a phrase for it, a stream just says when it was.
        return if (text.startsWith("Streamed ")) "Streamed $said".let { whole -> translate(whole).takeIf { it != whole } ?: said } else said
    }

    fun uploaded(item: VideoItem): String? = item.uploadedText()?.let(::ago)

    /** The line under a title: channel, views, and when it went up. "1 year ago" stays in one piece when it wraps. */
    fun subtitle(item: VideoItem, withChannel: Boolean = true): String = listOfNotNull(
        item.channelName.takeIf { withChannel && it.isNotBlank() },
        views(item)?.replace(' ', '\u00a0'), uploaded(item)?.replace(' ', '\u00a0'),
    ).joinToString(" · ")

    /** "19 Oct 2026". */
    fun date(epochSec: Long): String =
        if (english) fullDate(epochSec)
        else Instant.ofEpochSecond(epochSec).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
}

@Composable
fun rememberVideoWords(): VideoWords {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(context, locale) { VideoWords(context, locale) }
}
