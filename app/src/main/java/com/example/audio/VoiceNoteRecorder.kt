package com.example.audio

import android.content.Context
import android.media.MediaRecorder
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

private const val TAG = "VoiceNoteRecorder"
private const val MAX_RECORD_SECONDS = 60

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedSec: Int = 0,
    val amplitude: Float = 0f
)

data class RecordedVoiceNote(
    val filePath: String,
    val durationSec: Int
)

/**
 * Records real AAC (.m4a) user voice notes saved inside app-private storage
 * so they can be played inline in chat bubbles and heard directly by Aanya.
 */
class VoiceNoteRecorder(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(VoiceRecordingState())
    val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

    fun startRecording(onError: (String) -> Unit): Boolean {
        if (_state.value.isRecording) return true
        return try {
            val dir = File(context.filesDir, "user_voices").apply { mkdirs() }
            val file = File(dir, "uv_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(64_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            _state.value = VoiceRecordingState(isRecording = true, elapsedSec = 0, amplitude = 0.2f)
            startTicker()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording", e)
            cleanupRecorder(deleteFile = true)
            onError("Mic start nahi ho paaya — permission aur mic check karo.")
            false
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.isRecording) {
                val sec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(0)
                val amp = runCatching {
                    val raw = recorder?.maxAmplitude ?: 0
                    (raw / 18_000f).coerceIn(0.1f, 1.0f)
                }.getOrDefault(0.25f)
                _state.value = VoiceRecordingState(
                    isRecording = true,
                    elapsedSec = sec,
                    amplitude = amp
                )
                if (sec >= MAX_RECORD_SECONDS) break
                delay(120L)
            }
        }
    }

    fun stopAndSave(): RecordedVoiceNote? {
        val file = outputFile ?: return null
        val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
        val stoppedOk = runCatching {
            recorder?.stop()
        }.isSuccess
        cleanupRecorder(deleteFile = !stoppedOk || !file.exists() || file.length() < 256L)
        if (!stoppedOk || !file.exists() || file.length() < 256L) {
            return null
        }
        return RecordedVoiceNote(filePath = file.absolutePath, durationSec = durationSec)
    }

    fun cancelRecording() {
        runCatching { recorder?.stop() }
        cleanupRecorder(deleteFile = true)
    }

    private fun cleanupRecorder(deleteFile: Boolean) {
        tickerJob?.cancel()
        tickerJob = null
        runCatching {
            recorder?.reset()
            recorder?.release()
        }
        recorder = null
        if (deleteFile) {
            runCatching { outputFile?.delete() }
        }
        outputFile = null
        _state.value = VoiceRecordingState()
    }

    fun release() {
        cancelRecording()
        scope.cancel()
    }
}
