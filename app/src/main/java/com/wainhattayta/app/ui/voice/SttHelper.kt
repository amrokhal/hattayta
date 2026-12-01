package com.wainhattayta.app.ui.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Live Arabic speech-to-text, offline-first.
 *
 * Android's SpeechRecognizer only listens to the microphone — it cannot
 * transcribe a saved audio file. So this is used for voice *input* (search
 * query, item name), never for turning a stored voice note into text.
 *
 * Honest limits, enforced here:
 * - [isAvailable] is false when no recognition service exists at all.
 * - The intent asks for offline recognition first (EXTRA_PREFER_OFFLINE) and
 *   Arabic (ar-SA). If the device has no offline Arabic pack, recognition
 *   fails with a server/network error — the caller shows the "not available
 *   offline" message and keeps the typed/audio alternative. Recordings are
 *   never uploaded by this app to make recognition work.
 */
object SttHelper {

    fun isAvailable(context: Context): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    /**
     * Listens once, in Arabic, preferring the on-device engine. Exactly one of
     * [onResult] / [onError] is called, then the recognizer is destroyed.
     * Must be called from the main thread.
     */
    fun listenOnce(
        context: Context,
        onResult: (String) -> Unit,
        onError: (Int) -> Unit,
    ) {
        if (!isAvailable(context)) {
            onError(SpeechRecognizer.ERROR_CLIENT)
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        var done = false
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onResults(results: Bundle?) {
                if (done) return
                done = true
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                recognizer.destroy()
                if (text.isNotBlank()) onResult(text) else onError(SpeechRecognizer.ERROR_NO_MATCH)
            }

            override fun onError(error: Int) {
                if (done) return
                done = true
                recognizer.destroy()
                onError(error)
            }
        })
        recognizer.startListening(intent)
    }
}

/** A mic permission request that calls [onGranted] only when the user allows it. */
@Composable
fun rememberMicPermissionLauncher(
    onGranted: () -> Unit,
    onDenied: (() -> Unit)? = null,
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onGranted() else onDenied?.invoke()
    }
    return remember(launcher) {
        { launcher.launch(android.Manifest.permission.RECORD_AUDIO) }
    }
}
