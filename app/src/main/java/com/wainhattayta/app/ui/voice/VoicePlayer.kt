package com.wainhattayta.app.ui.voice

import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** "1:05" for 65_000 ms. */
fun formatVoiceDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).toInt()
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

/**
 * Plays one voice note at a time. The UI reads [playingPath] (null = nothing
 * playing) and [isPlaying] to draw play/pause; completion resets both.
 */
class VoicePlayer {

    private var player: MediaPlayer? = null

    private val _playingPath = MutableStateFlow<String?>(null)
    val playingPath: StateFlow<String?> = _playingPath.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    fun play(path: String) {
        if (_playingPath.value == path && _isPlaying.value) {
            pause()
            return
        }
        stop()
        try {
            val p = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ -> stop(); true }
                prepare()
                start()
            }
            player = p
            _playingPath.value = path
            _isPlaying.value = true
        } catch (_: Exception) {
            stop()
        }
    }

    fun pause() {
        val p = player ?: return
        if (p.isPlaying) p.pause()
        _isPlaying.value = false
    }

    fun resume() {
        val p = player ?: return
        if (!_isPlaying.value) {
            p.start()
            _isPlaying.value = true
        }
    }

    fun toggle(path: String) {
        if (_playingPath.value == path) {
            if (_isPlaying.value) pause() else resume()
        } else {
            play(path)
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playingPath.value = null
        _isPlaying.value = false
    }
}
