package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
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
import java.io.File

private const val TAG = "VoiceNotePlayer"

data class VoicePlaybackState(
    val activeMessageId: Long? = null,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val durationSec: Int = 0
)

/**
 * Plays real synthesized Gemini TTS Hinglish voice notes (.wav) via MediaPlayer
 * with exact playback progress synced to the Instagram-style waveform bars.
 */
class VoiceNotePlayer(@Suppress("UNUSED_PARAMETER") context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun setLoading(messageId: Long) {
        stop()
        _state.value = VoicePlaybackState(
            activeMessageId = messageId,
            isLoading = true,
            isPlaying = false,
            progress = 0f
        )
    }

    fun playFile(
        messageId: Long,
        filePath: String,
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        onError: (String) -> Unit
    ) {
        val current = _state.value
        if (current.activeMessageId == messageId && current.isPlaying) {
            stop()
            return
        }

        stop()
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44) {
            onError("Voice note file nahi mili, dobara generate karo.")
            return
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    val totalMs = player.duration.coerceAtLeast(1)
                    _state.value = VoicePlaybackState(
                        activeMessageId = messageId,
                        isLoading = false,
                        isPlaying = true,
                        progress = 0f,
                        durationSec = (totalMs / 1000).coerceAtLeast(1)
                    )
                    player.setVolume(1.0f, 1.0f)
                    player.start()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                        (kotlin.math.abs(speed - 1.0f) > 0.02f || kotlin.math.abs(pitch - 1.0f) > 0.02f)
                    ) {
                        runCatching {
                            player.playbackParams = PlaybackParams()
                                .setSpeed(speed.coerceIn(0.8f, 1.3f))
                                .setPitch(pitch.coerceIn(0.85f, 1.25f))
                        }.onFailure { err ->
                            Log.w(TAG, "Skipping unsupported PlaybackParams", err)
                        }
                    }
                    startProgressPolling(messageId, player)
                }
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                    stop()
                    onError("Voice note play nahi ho paayi (code $what/$extra).")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaPlayer", e)
            stop()
            onError(e.localizedMessage ?: "Voice playback failed.")
        }
    }

    private fun startProgressPolling(messageId: Long, player: MediaPlayer) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (mediaPlayer === player) {
                runCatching {
                    val dur = player.duration.coerceAtLeast(1)
                    val pos = player.currentPosition.coerceIn(0, dur)
                    _state.value = _state.value.copy(
                        activeMessageId = messageId,
                        isPlaying = player.isPlaying,
                        progress = pos.toFloat() / dur.toFloat(),
                        durationSec = (dur / 1000).coerceAtLeast(1)
                    )
                }
                delay(60L)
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
        _state.value = VoicePlaybackState()
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
