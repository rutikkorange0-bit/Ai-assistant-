package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "MusicPreviewPlayer"

data class MusicPlaybackState(
    val activeKey: String? = null,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val durationSec: Int = 30
)

/**
 * Streams real 30-second song previews from URLs inside Instagram-style music bubbles
 * and inside the music picker sheet.
 */
class MusicPreviewPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    fun togglePreview(
        key: String,
        previewUrl: String?,
        onError: (String) -> Unit
    ) {
        val current = _state.value
        if (current.activeKey == key && (current.isPlaying || current.isLoading)) {
            stop()
            return
        }
        if (previewUrl.isNullOrBlank()) {
            onError("Is song ka preview available nahi hai — 'Listen' tap karke full song kholo.")
            return
        }

        stop()
        _state.value = MusicPlaybackState(activeKey = key, isLoading = true, isPlaying = false)

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(previewUrl)
                setOnPreparedListener { player ->
                    val durMs = player.duration.coerceAtLeast(1)
                    _state.value = MusicPlaybackState(
                        activeKey = key,
                        isLoading = false,
                        isPlaying = true,
                        progress = 0f,
                        durationSec = (durMs / 1000).coerceAtLeast(1)
                    )
                    player.setVolume(1.0f, 1.0f)
                    player.start()
                    startPolling(key, player)
                }
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "Music preview error what=$what extra=$extra")
                    stop()
                    onError("Song preview play nahi ho paaya (code $what/$extra).")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stream music preview", e)
            stop()
            onError(e.localizedMessage ?: "Preview playback fail ho gaya.")
        }
    }

    private fun startPolling(key: String, player: MediaPlayer) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (mediaPlayer === player) {
                runCatching {
                    val dur = player.duration.coerceAtLeast(1)
                    val pos = player.currentPosition.coerceIn(0, dur)
                    _state.value = _state.value.copy(
                        activeKey = key,
                        isPlaying = player.isPlaying,
                        progress = pos.toFloat() / dur.toFloat(),
                        durationSec = (dur / 1000).coerceAtLeast(1)
                    )
                }
                delay(80L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        _state.value = MusicPlaybackState()
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
