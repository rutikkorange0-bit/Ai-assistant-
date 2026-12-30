package com.example.data

import android.graphics.Bitmap
import com.example.data.ai.AiRepository
import com.example.data.ai.CompanionReply
import com.example.data.ai.SynthesizedVoice
import com.example.data.local.ChatHistoryBackup
import com.example.data.local.ChatMessageEntity
import com.example.data.local.CompanionDao
import com.example.data.local.CompanionSettingsEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MoodLogEntity
import com.example.data.local.SeedData
import com.example.data.music.MusicSearchService
import com.example.data.music.TrackSearchResult
import com.example.media.ReelLinkHelper
import com.example.model.CompanionVibe
import com.example.model.MemoryCategory
import com.example.model.MoodType
import com.example.model.VoicePersona
import com.example.util.safeTake
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

data class PendingVoiceSynth(
    val messageId: Long,
    val script: String,
    val styleDirection: String?,
    val voicePersona: VoicePersona
)

data class CompanionTurnResult(
    val reply: CompanionReply,
    val pendingVoiceSynth: PendingVoiceSynth? = null
)

class CompanionRepository(
    private val dao: CompanionDao,
    private val aiRepository: AiRepository,
    private val backup: ChatHistoryBackup? = null,
    private val onCheckpoint: (() -> Unit)? = null
) {
    val isLiveAiEnabled: Boolean get() = aiRepository.isLiveAiEnabled

    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val memories: Flow<List<MemoryEntity>> = dao.observeMemories()
    val moodLogs: Flow<List<MoodLogEntity>> = dao.observeMoodLogs()
    val settings: Flow<CompanionSettingsEntity> = dao.observeSettings().map {
        it ?: CompanionSettingsEntity()
    }

    suspend fun ensureSeeded() {
        if (dao.getMessageCount() == 0) {
            val restored = backup?.restoreIfAvailable(dao) ?: 0
            if (restored == 0) {
                SeedData.initialMessages().forEach { dao.insertMessage(it) }
                SeedData.initialMemories().forEach { dao.insertMemory(it) }
                SeedData.initialMoodLogs().forEach { dao.insertMoodLog(it) }
                dao.upsertSettings(CompanionSettingsEntity())
                persistDurably()
            }
        } else {
            // Keep mirror fresh on every app launch
            persistDurably()
        }
    }

    suspend fun persistDurably(): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        val ok = backup?.saveSnapshot(dao) ?: false
        onCheckpoint?.invoke()
        ok
    }

    suspend fun backupNow(): Boolean = persistDurably()

    suspend fun restoreFromBackup(): Int {
        val count = backup?.restoreIfAvailable(dao) ?: 0
        if (count > 0) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                onCheckpoint?.invoke()
            }
        }
        return count
    }

    fun lastBackupTimestamp(): Long? = backup?.getLastBackupTimestamp()

    suspend fun saveUserMessage(
        text: String,
        messageType: String = "TEXT",
        stickerId: String? = null
    ) {
        dao.insertMessage(
            ChatMessageEntity(
                text = text,
                isFromUser = true,
                timestamp = System.currentTimeMillis(),
                messageType = messageType,
                stickerId = stickerId,
                isSamplePreview = false
            )
        )
        persistDurably()
    }

    suspend fun saveUserPhotoMessage(imagePath: String, caption: String) {
        dao.insertMessage(
            ChatMessageEntity(
                text = caption.trim(),
                isFromUser = true,
                timestamp = System.currentTimeMillis(),
                messageType = "PHOTO",
                imagePath = imagePath,
                isSamplePreview = false
            )
        )
        persistDurably()
    }

    suspend fun saveUserVoiceMessage(audioPath: String, durationSec: Int) {
        dao.insertMessage(
            ChatMessageEntity(
                text = "Voice note",
                isFromUser = true,
                timestamp = System.currentTimeMillis(),
                messageType = "VOICE_NOTE",
                voiceAudioPath = audioPath,
                voiceDurationSec = durationSec.coerceAtLeast(1),
                isSamplePreview = false
            )
        )
        persistDurably()
    }

    suspend fun saveUserMusicMessage(track: TrackSearchResult, note: String) {
        dao.insertMessage(
            ChatMessageEntity(
                text = note.trim(),
                isFromUser = true,
                timestamp = System.currentTimeMillis(),
                messageType = "MUSIC",
                isSamplePreview = false,
                musicTitle = track.title,
                musicArtist = track.artist,
                musicLanguage = track.genre,
                musicArtworkUrl = track.artworkUrl,
                musicPreviewUrl = track.previewUrl
            )
        )
        persistDurably()
    }

    suspend fun saveUserReelMessage(
        reelUrl: String,
        creator: String,
        title: String,
        thumbnailUrl: String?,
        note: String
    ) {
        dao.insertMessage(
            ChatMessageEntity(
                text = note.trim(),
                isFromUser = true,
                timestamp = System.currentTimeMillis(),
                messageType = "REEL",
                isSamplePreview = false,
                reelUrl = reelUrl,
                reelCreator = creator,
                reelTitle = title,
                reelThumbnailUrl = thumbnailUrl
            )
        )
        persistDurably()
    }

    suspend fun requestCompanionReply(
        userMessage: String,
        vibe: CompanionVibe,
        forceVoiceNote: Boolean = false,
        forceSelfie: Boolean = false,
        forceSticker: Boolean = false,
        forceMusic: Boolean = false,
        forceReel: Boolean = false,
        attachedImage: Bitmap? = null,
        attachedAudioBytes: ByteArray? = null,
        attachedAudioMime: String = "audio/mp4"
    ): CompanionTurnResult {
        val currentSettings = dao.getSettingsOnce() ?: CompanionSettingsEntity()
        val recentHistory = dao.getRecentMessages(limit = 16).reversed()
        val recentMemories = dao.getRecentMemories()

        val reply = aiRepository.generateReply(
            userMessage = userMessage,
            vibe = vibe,
            currentState = currentSettings,
            recentHistory = recentHistory,
            recentMemories = recentMemories,
            forceVoiceNote = forceVoiceNote,
            forceSelfie = forceSelfie,
            forceSticker = forceSticker,
            forceMusic = forceMusic,
            forceReel = forceReel,
            attachedImage = attachedImage,
            attachedAudioBytes = attachedAudioBytes,
            attachedAudioMime = attachedAudioMime
        )

        val baseTime = System.currentTimeMillis()
        reply.replyMessages.forEachIndexed { idx, line ->
            dao.insertMessage(
                ChatMessageEntity(
                    text = line,
                    isFromUser = false,
                    timestamp = baseTime + (idx * 220L),
                    messageType = "TEXT",
                    moodTag = reply.aanyaOwnMood.name,
                    isSamplePreview = false
                )
            )
        }

        var nextOffset = (reply.replyMessages.size * 220L) + 220L

        if (reply.selfieResName != null) {
            dao.insertMessage(
                ChatMessageEntity(
                    text = reply.selfieCaption.orEmpty(),
                    isFromUser = false,
                    timestamp = baseTime + nextOffset,
                    messageType = "SELFIE",
                    selfieResName = reply.selfieResName,
                    moodTag = reply.aanyaOwnMood.name,
                    isSamplePreview = false
                )
            )
            nextOffset += 220L
        }

        var pendingSynth: PendingVoiceSynth? = null
        if (reply.voiceNoteScript != null) {
            val insertedId = dao.insertMessage(
                ChatMessageEntity(
                    text = reply.voiceNoteScript,
                    isFromUser = false,
                    timestamp = baseTime + nextOffset,
                    messageType = "VOICE_NOTE",
                    voiceDurationSec = reply.voiceDurationSec,
                    voiceStyle = reply.voiceStyle,
                    moodTag = reply.aanyaOwnMood.name,
                    isSamplePreview = false
                )
            )
            pendingSynth = PendingVoiceSynth(
                messageId = insertedId,
                script = reply.voiceNoteScript,
                styleDirection = reply.voiceStyle,
                voicePersona = VoicePersona.safeValueOf(currentSettings.voiceName)
            )
            nextOffset += 220L
        }

        if (reply.stickerId != null) {
            dao.insertMessage(
                ChatMessageEntity(
                    text = "",
                    isFromUser = false,
                    timestamp = baseTime + nextOffset,
                    messageType = "STICKER",
                    stickerId = reply.stickerId,
                    moodTag = reply.aanyaOwnMood.name,
                    isSamplePreview = false
                )
            )
            nextOffset += 220L
        }

        if (!reply.musicTitle.isNullOrBlank()) {
            val artistQuery = reply.musicArtist.orEmpty()
            val match = runCatching {
                MusicSearchService.findBestMatch(reply.musicTitle, artistQuery)
            }.getOrNull()
            dao.insertMessage(
                ChatMessageEntity(
                    text = reply.musicNote.orEmpty(),
                    isFromUser = false,
                    timestamp = baseTime + nextOffset,
                    messageType = "MUSIC",
                    moodTag = reply.aanyaOwnMood.name,
                    isSamplePreview = false,
                    musicTitle = match?.title ?: reply.musicTitle,
                    musicArtist = match?.artist ?: artistQuery.ifBlank { "Global Artist" },
                    musicLanguage = reply.musicLanguage ?: match?.genre ?: "World",
                    musicArtworkUrl = match?.artworkUrl,
                    musicPreviewUrl = match?.previewUrl
                )
            )
            nextOffset += 220L
        }

        if (!reply.reelHashtag.isNullOrBlank()) {
            val cleanTag = ReelLinkHelper.cleanTagName(reply.reelHashtag)
            dao.insertMessage(
                ChatMessageEntity(
                    text = reply.reelNote.orEmpty(),
                    isFromUser = false,
                    timestamp = baseTime + nextOffset,
                    messageType = "REEL",
                    moodTag = reply.aanyaOwnMood.name,
                    isSamplePreview = false,
                    reelUrl = ReelLinkHelper.buildHashtagReelUrl(cleanTag),
                    reelCreator = "reels.$cleanTag",
                    reelTitle = reply.reelTitle?.ifBlank { "Mood Reel • #$cleanTag" } ?: "Mood Reel • #$cleanTag"
                )
            )
        }

        if (!reply.newMemoryTitle.isNullOrBlank() && !reply.newMemoryDetail.isNullOrBlank()) {
            val alreadyExists = recentMemories.any {
                it.title.equals(reply.newMemoryTitle, ignoreCase = true)
            }
            if (!alreadyExists) {
                dao.insertMemory(
                    MemoryEntity(
                        title = reply.newMemoryTitle,
                        detail = reply.newMemoryDetail,
                        category = MemoryCategory.SPECIAL.name,
                        createdAt = baseTime
                    )
                )
            }
        }

        val updatedSettings = currentSettings.copy(
            currentMood = reply.detectedUserMood.name,
            aanyaOwnMood = reply.aanyaOwnMood.name,
            aanyaInnerThought = reply.aanyaInnerThought,
            aanyaEnergy = (currentSettings.aanyaEnergy + reply.energyDelta).coerceIn(15, 100),
            aanyaCloseness = (currentSettings.aanyaCloseness + reply.closenessDelta).coerceIn(10, 100)
        )
        dao.upsertSettings(updatedSettings)

        dao.insertMoodLog(
            MoodLogEntity(
                mood = reply.detectedUserMood.name,
                note = userMessage.safeTake(48),
                timestamp = baseTime
            )
        )
        persistDurably()
        return CompanionTurnResult(reply = reply, pendingVoiceSynth = pendingSynth)
    }

    suspend fun preSynthesizeVoice(pending: PendingVoiceSynth) {
        runCatching {
            val voice = aiRepository.synthesizeVoiceNote(
                messageId = pending.messageId,
                script = pending.script,
                styleDirection = pending.styleDirection,
                voicePersona = pending.voicePersona
            )
            dao.updateVoiceAudio(pending.messageId, voice.filePath, voice.durationSec)
            persistDurably()
        }
    }

    suspend fun ensureVoiceAudio(
        message: ChatMessageEntity,
        voicePersona: VoicePersona
    ): SynthesizedVoice {
        val existingPath = message.voiceAudioPath
        if (!existingPath.isNullOrBlank() && File(existingPath).exists()) {
            return SynthesizedVoice(existingPath, message.voiceDurationSec.coerceAtLeast(1))
        }
        val voice = aiRepository.synthesizeVoiceNote(
            messageId = message.id,
            script = message.text,
            styleDirection = message.voiceStyle,
            voicePersona = voicePersona
        )
        dao.updateVoiceAudio(message.id, voice.filePath, voice.durationSec)
        persistDurably()
        return voice
    }

    suspend fun synthesizePreviewVoice(voicePersona: VoicePersona): SynthesizedVoice {
        val sampleScript = "Heyy... suno na! Main Aanya hoon. Ab meri voice bilkul real aur natural lag rahi hai na? Batao kaisa laga!"
        return aiRepository.synthesizeVoiceNote(
            messageId = -999L,
            script = sampleScript,
            styleDirection = "Speak like a sweet, cheerful, natural 19-year-old Indian girl talking warmly in Hinglish to a close friend she likes, gentle smile in voice, casual pauses.",
            voicePersona = voicePersona
        )
    }

    suspend fun toggleReaction(messageId: Long, emoji: String, currentReaction: String?) {
        val next = if (currentReaction == emoji) null else emoji
        dao.updateReaction(messageId, next)
        persistDurably()
    }

    suspend fun addMemory(title: String, detail: String, category: MemoryCategory) {
        dao.insertMemory(
            MemoryEntity(
                title = title.trim(),
                detail = detail.trim(),
                category = category.name,
                createdAt = System.currentTimeMillis()
            )
        )
        persistDurably()
    }

    suspend fun deleteMemory(id: Long) {
        dao.deleteMemory(id)
        persistDurably()
    }

    suspend fun logMood(mood: MoodType, note: String) {
        dao.insertMoodLog(
            MoodLogEntity(
                mood = mood.name,
                note = note.ifBlank { mood.hinglishLabel },
                timestamp = System.currentTimeMillis()
            )
        )
        persistDurably()
    }

    suspend fun updateSettings(settings: CompanionSettingsEntity) {
        dao.upsertSettings(settings)
        persistDurably()
    }

    suspend fun resetChat() {
        // Archive the full chat history safely before starting a fresh thread
        backup?.archiveCurrentSnapshot(dao)
        dao.clearMessages()
        SeedData.initialMessages().forEach { dao.insertMessage(it) }
        persistDurably()
    }
}
