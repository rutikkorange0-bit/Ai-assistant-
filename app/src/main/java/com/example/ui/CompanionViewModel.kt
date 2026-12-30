package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MusicPlaybackState
import com.example.audio.MusicPreviewPlayer
import com.example.audio.VoiceNotePlayer
import com.example.audio.VoiceNoteRecorder
import com.example.audio.VoicePlaybackState
import com.example.audio.VoiceRecordingState
import com.example.data.CompanionRepository
import com.example.data.ai.FirebaseAiRepository
import com.example.data.ai.formatFriendlyAiError
import com.example.data.local.ChatHistoryBackup
import com.example.data.local.ChatMessageEntity
import com.example.data.local.CompanionDatabase
import com.example.data.local.CompanionSettingsEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MoodLogEntity
import com.example.data.music.MusicMoodFilter
import com.example.data.music.MusicSearchService
import com.example.data.music.TrackSearchResult
import com.example.media.ImageAttachmentHelper
import com.example.media.ReelLinkHelper
import com.example.media.ReelMoodPack
import com.example.model.AppTab
import com.example.model.CompanionVibe
import com.example.model.MemoryCategory
import com.example.model.MoodType
import com.example.model.StickerCatalog
import com.example.model.VoicePersona
import com.example.util.safeTake
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "CompanionViewModel"

data class CompanionUiState(
    val activeTab: AppTab = AppTab.CHAT,
    val draftMessage: String = "",
    val isTyping: Boolean = false,
    val isStickerTrayOpen: Boolean = false,
    val isResetDialogOpen: Boolean = false,
    val isAddMemoryDialogOpen: Boolean = false,
    val activeReactionMessageId: Long? = null,
    val lightboxMessage: ChatMessageEntity? = null,
    val showAanyaMindDialog: Boolean = false,
    val pendingPhotoPath: String? = null,
    val isMusicSheetOpen: Boolean = false,
    val musicSearchQuery: String = "",
    val musicFilter: MusicMoodFilter = MusicMoodFilter.GLOBAL_TRENDING,
    val musicResults: List<TrackSearchResult> = emptyList(),
    val isSearchingMusic: Boolean = false,
    val isReelSheetOpen: Boolean = false,
    val pendingReelUrl: String = "",
    val lastBackupTime: Long? = null,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
)

class CompanionViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application
    private val db = CompanionDatabase.getInstance(application)
    private val aiRepository = FirebaseAiRepository(application)
    private val historyBackup = ChatHistoryBackup(application)
    private val repository = CompanionRepository(
        dao = db.companionDao(),
        aiRepository = aiRepository,
        backup = historyBackup,
        onCheckpoint = { db.checkpointNow() }
    )
    private val voicePlayer = VoiceNotePlayer(application)
    private val voiceRecorder = VoiceNoteRecorder(application)
    private val musicPlayer = MusicPreviewPlayer()
    private var musicSearchJob: Job? = null

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val moodLogs: StateFlow<List<MoodLogEntity>> = repository.moodLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<CompanionSettingsEntity> = repository.settings
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CompanionSettingsEntity()
        )

    val voiceState: StateFlow<VoicePlaybackState> = voicePlayer.state
    val recordingState: StateFlow<VoiceRecordingState> = voiceRecorder.state
    val musicState: StateFlow<MusicPlaybackState> = musicPlayer.state

    private val _uiState = MutableStateFlow(CompanionUiState())
    val uiState: StateFlow<CompanionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _uiState.update { it.copy(lastBackupTime = repository.lastBackupTimestamp()) }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                isStickerTrayOpen = if (tab != AppTab.CHAT) false else it.isStickerTrayOpen,
                activeReactionMessageId = null
            )
        }
    }

    fun updateDraft(text: String) {
        _uiState.update { it.copy(draftMessage = text) }
    }

    fun toggleStickerTray() {
        _uiState.update {
            it.copy(
                isStickerTrayOpen = !it.isStickerTrayOpen,
                activeReactionMessageId = null
            )
        }
    }

    fun closeStickerTray() {
        _uiState.update { it.copy(isStickerTrayOpen = false) }
    }

    private fun handleReplyResult(pendingVoice: com.example.data.PendingVoiceSynth?) {
        if (pendingVoice != null) {
            viewModelScope.launch {
                repository.preSynthesizeVoice(pendingVoice)
            }
        }
    }

    fun sendMessage(
        overrideText: String? = null,
        forceVoiceNote: Boolean = false,
        forceSelfie: Boolean = false,
        forceSticker: Boolean = false,
        forceMusic: Boolean = false,
        forceReel: Boolean = false
    ) {
        val text = (overrideText ?: _uiState.value.draftMessage).trim()
        if (text.isEmpty() || _uiState.value.isTyping) return

        _uiState.update {
            it.copy(
                draftMessage = if (overrideText == null) "" else it.draftMessage,
                isStickerTrayOpen = false,
                isTyping = true,
                activeReactionMessageId = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                repository.saveUserMessage(text = text, messageType = "TEXT")
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = text,
                    vibe = vibe,
                    forceVoiceNote = forceVoiceNote,
                    forceSelfie = forceSelfie,
                    forceSticker = forceSticker,
                    forceMusic = forceMusic,
                    forceReel = forceReel
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun retryLastUserMessage() {
        val lastMsg = messages.value.lastOrNull() ?: return
        if (!lastMsg.isFromUser || _uiState.value.isTyping) return
        _uiState.update { it.copy(isTyping = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val prompt = lastMsg.text.ifBlank { "Hey!" }
                val result = repository.requestCompanionReply(
                    userMessage = prompt,
                    vibe = vibe
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Retry reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun onGalleryPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            val savedFile = ImageAttachmentHelper.copyAndResizeImage(appContext, uri)
            if (savedFile != null) {
                _uiState.update { it.copy(pendingPhotoPath = savedFile.absolutePath, isStickerTrayOpen = false) }
            } else {
                _uiState.update { it.copy(errorMessage = "Photo load nahi ho paayi — dusri image try karo.") }
            }
        }
    }

    fun cancelPendingPhoto() {
        val path = _uiState.value.pendingPhotoPath
        _uiState.update { it.copy(pendingPhotoPath = null) }
        if (!path.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(path).delete() }
            }
        }
    }

    fun sendPendingPhoto(caption: String) {
        val path = _uiState.value.pendingPhotoPath ?: return
        if (_uiState.value.isTyping) return
        _uiState.update {
            it.copy(
                pendingPhotoPath = null,
                isTyping = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            try {
                repository.saveUserPhotoMessage(path, caption)
                val bitmap = ImageAttachmentHelper.loadBitmapForAi(path)
                val prompt = caption.ifBlank { "Dekho maine gallery se ye photo bheji hai!" }
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = prompt,
                    vibe = vibe,
                    attachedImage = bitmap
                )
                bitmap?.recycle()
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun startVoiceRecording() {
        if (_uiState.value.isTyping) return
        voicePlayer.stop()
        musicPlayer.stop()
        voiceRecorder.startRecording(
            onError = { err -> _uiState.update { it.copy(errorMessage = err) } }
        )
    }

    fun cancelVoiceRecording() {
        voiceRecorder.cancelRecording()
    }

    fun stopAndSendVoiceNote() {
        val recorded = voiceRecorder.stopAndSave()
        if (recorded == null) {
            _uiState.update { it.copy(snackbarMessage = "Voice note bahut chhota tha — thoda lamba bolo.") }
            return
        }
        if (_uiState.value.isTyping) return
        _uiState.update { it.copy(isTyping = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                repository.saveUserVoiceMessage(recorded.filePath, recorded.durationSec)
                val audioBytes = withContext(Dispatchers.IO) {
                    runCatching { File(recorded.filePath).readBytes() }.getOrNull()
                }
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = "Maine tumhe apna ${recorded.durationSec}-second ka voice note bheja hai — sun kar reply karo!",
                    vibe = vibe,
                    attachedAudioBytes = audioBytes,
                    attachedAudioMime = "audio/mp4"
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice note reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun showMicPermissionDenied() {
        _uiState.update {
            it.copy(errorMessage = "Voice note record karne ke liye microphone permission allow karo.")
        }
    }

    fun sendSticker(stickerId: String) {
        if (_uiState.value.isTyping) return
        val spec = StickerCatalog.findById(stickerId)
        _uiState.update {
            it.copy(
                isStickerTrayOpen = false,
                isTyping = true,
                activeReactionMessageId = null,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            try {
                repository.saveUserMessage(
                    text = spec.hinglishCaption,
                    messageType = "STICKER",
                    stickerId = spec.id
                )
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = "Sent sticker: ${spec.title} (${spec.hinglishCaption})",
                    vibe = vibe,
                    forceSticker = true
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sticker reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun requestVoiceNote() {
        sendMessage(
            overrideText = "Ek natural Hinglish voice note bhejo na apni awaz mein",
            forceVoiceNote = true
        )
    }

    fun requestSelfie() {
        sendMessage(
            overrideText = "Apni koi cute si photo bhejo na",
            forceSelfie = true
        )
    }

    fun requestMusic() {
        sendMessage(
            overrideText = "Apne mood ke hisaab se koi mast trending gaana bhejo na",
            forceMusic = true
        )
    }

    fun requestReel() {
        sendMessage(
            overrideText = "Apne mood ke hisaab se koi mast Instagram Reel bhejo na",
            forceReel = true
        )
    }

    fun openMusicSheet() {
        _uiState.update {
            it.copy(
                isMusicSheetOpen = true,
                isStickerTrayOpen = false,
                activeReactionMessageId = null
            )
        }
        if (_uiState.value.musicResults.isEmpty()) {
            loadMusicByFilter(_uiState.value.musicFilter)
        }
    }

    fun closeMusicSheet() {
        musicPlayer.stop()
        _uiState.update { it.copy(isMusicSheetOpen = false) }
    }

    fun updateMusicSearchQuery(query: String) {
        _uiState.update { it.copy(musicSearchQuery = query) }
        musicSearchJob?.cancel()
        musicSearchJob = viewModelScope.launch {
            delay(380L)
            if (query.isBlank()) {
                loadMusicByFilter(_uiState.value.musicFilter)
            } else {
                _uiState.update { it.copy(isSearchingMusic = true) }
                val tracks = MusicSearchService.searchTracks(query)
                _uiState.update { it.copy(musicResults = tracks, isSearchingMusic = false) }
            }
        }
    }

    fun selectMusicFilter(filter: MusicMoodFilter) {
        _uiState.update { it.copy(musicFilter = filter, musicSearchQuery = "") }
        loadMusicByFilter(filter)
    }

    private fun loadMusicByFilter(filter: MusicMoodFilter) {
        musicSearchJob?.cancel()
        musicSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingMusic = true) }
            val tracks = MusicSearchService.searchTracks(filter.query)
            _uiState.update { it.copy(musicResults = tracks, isSearchingMusic = false) }
        }
    }

    fun toggleMusicPreview(key: String, previewUrl: String?) {
        voicePlayer.stop()
        musicPlayer.togglePreview(
            key = key,
            previewUrl = previewUrl,
            onError = { err -> _uiState.update { it.copy(errorMessage = err) } }
        )
    }

    fun sendMusicTrack(track: TrackSearchResult, note: String) {
        if (_uiState.value.isTyping) return
        musicPlayer.stop()
        _uiState.update {
            it.copy(
                isMusicSheetOpen = false,
                isTyping = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            try {
                val finalNote = note.trim().ifBlank { "Ye gaana suno na, mood match kar raha hai 🎵" }
                repository.saveUserMusicMessage(track, finalNote)
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = "Shared a song with you: '${track.title}' by ${track.artist} (${track.genre}). Note: \"$finalNote\". React with your own honest feelings and feel free to share a song back if you want!",
                    vibe = vibe
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Music share reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun openReelSheet(initialUrl: String = "") {
        _uiState.update {
            it.copy(
                activeTab = AppTab.CHAT,
                isReelSheetOpen = true,
                pendingReelUrl = initialUrl,
                isStickerTrayOpen = false,
                activeReactionMessageId = null
            )
        }
    }

    fun closeReelSheet() {
        _uiState.update { it.copy(isReelSheetOpen = false, pendingReelUrl = "") }
    }

    fun handleSharedText(rawText: String) {
        val url = ReelLinkHelper.extractSupportedUrl(rawText)
        if (url != null) {
            openReelSheet(initialUrl = url)
        } else if (rawText.isNotBlank()) {
            _uiState.update {
                it.copy(activeTab = AppTab.CHAT, draftMessage = rawText.trim().safeTake(500))
            }
        }
    }

    fun sendReel(url: String, creator: String, note: String) {
        if (_uiState.value.isTyping) return
        _uiState.update {
            it.copy(
                isReelSheetOpen = false,
                pendingReelUrl = "",
                isTyping = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            try {
                val meta = ReelLinkHelper.fetchPreview(
                    rawUrl = url,
                    fallbackCreator = creator,
                    fallbackNote = note
                )
                val finalNote = note.trim().ifBlank { "Ye reel dekho na 😂" }
                repository.saveUserReelMessage(
                    reelUrl = meta.url,
                    creator = meta.creator,
                    title = meta.title,
                    thumbnailUrl = meta.thumbnailUrl,
                    note = finalNote
                )
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = "Shared an Instagram Reel with you from @${meta.creator}: \"${meta.title}\" (Link: ${meta.url}). My note: \"$finalNote\". React playfully and naturally like a real friend watching a Reel together!",
                    vibe = vibe
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reel share reply failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun sendMoodReel(pack: ReelMoodPack, note: String) {
        if (_uiState.value.isTyping) return
        _uiState.update {
            it.copy(
                isReelSheetOpen = false,
                pendingReelUrl = "",
                isTyping = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            try {
                val url = ReelLinkHelper.buildHashtagReelUrl(pack.hashtag)
                val finalNote = note.trim().ifBlank { pack.defaultNote }
                repository.saveUserReelMessage(
                    reelUrl = url,
                    creator = "reels.${pack.hashtag}",
                    title = "${pack.emoji} ${pack.defaultTitle}",
                    thumbnailUrl = null,
                    note = finalNote
                )
                val vibe = CompanionVibe.safeValueOf(settings.value.vibe)
                val result = repository.requestCompanionReply(
                    userMessage = "Shared a ${pack.label} mood Instagram Reel (#${pack.hashtag}) with you! Note: \"$finalNote\". React with your own honest feelings and feel free to share a matching Reel back!",
                    vibe = vibe
                )
                handleReplyResult(result.pendingVoiceSynth)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mood reel share failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    fun toggleVoicePlayback(message: ChatMessageEntity) {
        musicPlayer.stop()
        val playback = voiceState.value
        if (playback.activeMessageId == message.id && (playback.isPlaying || playback.isLoading)) {
            voicePlayer.stop()
            return
        }

        // Play user's own recorded voice note immediately without TTS synthesis
        if (message.isFromUser) {
            val path = message.voiceAudioPath
            if (path.isNullOrBlank() || !File(path).exists()) {
                _uiState.update { it.copy(errorMessage = "Voice recording file nahi mili.") }
                return
            }
            voicePlayer.playFile(
                messageId = message.id,
                filePath = path,
                speed = 1.0f,
                pitch = 1.0f,
                onError = { err -> _uiState.update { it.copy(errorMessage = err) } }
            )
            return
        }

        val current = settings.value
        val persona = VoicePersona.safeValueOf(current.voiceName)

        viewModelScope.launch {
            try {
                voicePlayer.setLoading(message.id)
                val voice = repository.ensureVoiceAudio(message, persona)
                voicePlayer.playFile(
                    messageId = message.id,
                    filePath = voice.filePath,
                    speed = current.voiceRate,
                    pitch = current.voicePitch,
                    onError = { err -> _uiState.update { it.copy(errorMessage = err) } }
                )
            } catch (e: CancellationException) {
                voicePlayer.stop()
                throw e
            } catch (e: Exception) {
                voicePlayer.stop()
                Log.e(TAG, "Gemini TTS failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            }
        }
    }

    fun testVoicePreview() {
        musicPlayer.stop()
        val playback = voiceState.value
        if (playback.activeMessageId == -999L && (playback.isPlaying || playback.isLoading)) {
            voicePlayer.stop()
            return
        }

        val current = settings.value
        val persona = VoicePersona.safeValueOf(current.voiceName)

        viewModelScope.launch {
            try {
                voicePlayer.setLoading(-999L)
                val voice = repository.synthesizePreviewVoice(persona)
                voicePlayer.playFile(
                    messageId = -999L,
                    filePath = voice.filePath,
                    speed = current.voiceRate,
                    pitch = current.voicePitch,
                    onError = { err -> _uiState.update { it.copy(errorMessage = err) } }
                )
            } catch (e: CancellationException) {
                voicePlayer.stop()
                throw e
            } catch (e: Exception) {
                voicePlayer.stop()
                Log.e(TAG, "Preview TTS failed", e)
                _uiState.update { it.copy(errorMessage = formatFriendlyAiError(e)) }
            }
        }
    }

    fun openReactionPicker(messageId: Long) {
        _uiState.update {
            it.copy(
                activeReactionMessageId = if (it.activeReactionMessageId == messageId) null else messageId
            )
        }
    }

    fun dismissReactionPicker() {
        _uiState.update { it.copy(activeReactionMessageId = null) }
    }

    fun toggleReaction(message: ChatMessageEntity, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(message.id, emoji, message.reactionEmoji)
            _uiState.update { it.copy(activeReactionMessageId = null) }
        }
    }

    fun openLightbox(message: ChatMessageEntity) {
        _uiState.update { it.copy(lightboxMessage = message) }
    }

    fun closeLightbox() {
        _uiState.update { it.copy(lightboxMessage = null) }
    }

    fun setResetDialogOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                isResetDialogOpen = open,
                lastBackupTime = if (open) repository.lastBackupTimestamp() else it.lastBackupTime
            )
        }
    }

    fun flushDurably() {
        viewModelScope.launch {
            repository.persistDurably()
        }
    }

    fun saveManualBackup() {
        viewModelScope.launch {
            val ok = repository.backupNow()
            _uiState.update {
                it.copy(
                    lastBackupTime = repository.lastBackupTimestamp(),
                    snackbarMessage = if (ok) {
                        "Chat history backup safe save ho gaya ✅"
                    } else {
                        "Backup save nahi ho paaya, phir se try karo."
                    }
                )
            }
        }
    }

    fun restoreHistoryBackup() {
        viewModelScope.launch {
            val count = repository.restoreFromBackup()
            _uiState.update {
                it.copy(
                    isResetDialogOpen = false,
                    lastBackupTime = repository.lastBackupTimestamp(),
                    snackbarMessage = if (count > 0) {
                        "$count saved messages restore ho gaye!"
                    } else {
                        "Koi extra backup nahi mila — tumhari chat already safe hai."
                    }
                )
            }
        }
    }

    fun resetChat() {
        voicePlayer.stop()
        voiceRecorder.cancelRecording()
        viewModelScope.launch {
            repository.resetChat()
            _uiState.update {
                it.copy(
                    isResetDialogOpen = false,
                    lastBackupTime = repository.lastBackupTimestamp(),
                    snackbarMessage = "Purani chat archive save hai, fresh thread shuru ho gayi!"
                )
            }
        }
    }

    fun setAddMemoryDialogOpen(open: Boolean) {
        _uiState.update { it.copy(isAddMemoryDialogOpen = open) }
    }

    fun addMemory(title: String, detail: String, category: MemoryCategory) {
        if (title.isBlank() || detail.isBlank()) return
        viewModelScope.launch {
            repository.addMemory(title, detail, category)
            _uiState.update {
                it.copy(
                    isAddMemoryDialogOpen = false,
                    snackbarMessage = "Aanya ne ye memory save kar li"
                )
            }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            repository.deleteMemory(id)
        }
    }

    fun checkInMood(mood: MoodType) {
        viewModelScope.launch {
            repository.logMood(mood, mood.hinglishLabel)
            repository.updateSettings(settings.value.copy(currentMood = mood.name))
            _uiState.update {
                it.copy(snackbarMessage = "${mood.emoji} ${mood.hinglishLabel} — note kar liya!")
            }
        }
    }

    fun updateVibe(vibe: CompanionVibe) {
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(vibe = vibe.name))
        }
    }

    fun updateVoiceName(voiceName: String) {
        voicePlayer.stop()
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(voiceName = voiceName))
        }
    }

    fun updateVoiceRate(rate: Float) {
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(voiceRate = rate))
        }
    }

    fun updateVoicePitch(pitch: Float) {
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(voicePitch = pitch))
        }
    }

    fun setAanyaMindDialogOpen(open: Boolean) {
        _uiState.update { it.copy(showAanyaMindDialog = open) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        voicePlayer.release()
        voiceRecorder.release()
        musicPlayer.release()
        super.onCleared()
    }
}
