package io.github.shoalapps.swordfish.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.swordfish.AppLanguage

/**
 * Speaking instead of typing. The phone's own voice app listens and hands back the words, so CuttleTube
 * never needs the microphone.
 */
object VoiceSearch {
    /** Set by tests, whose phones have no voice app. */
    @VisibleForTesting var pretendAvailable = false

    fun available(context: Context): Boolean =
        pretendAvailable || Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null

    fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, AppLanguage.translate("Search YouTube"))

    /** The likeliest words come first. */
    fun heard(data: Intent?): String? =
        data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() }?.trim()
}

/** A microphone that hands what you said to [onHeard]. Phones without a voice app don't get one. */
@Composable
fun VoiceSearchButton(onHeard: (String) -> Unit) {
    val context = LocalContext.current
    if (!remember { VoiceSearch.available(context) }) return
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) VoiceSearch.heard(result.data)?.let(onHeard)
    }
    IconButton(onClick = {
        try { listen.launch(VoiceSearch.intent()) }
        catch (_: ActivityNotFoundException) { toast(context, "Couldn't open voice search") }
        catch (_: SecurityException) { toast(context, "Couldn't open voice search") }
    }) { Icon(Icons.Rounded.Mic, "Search by voice") }
}
