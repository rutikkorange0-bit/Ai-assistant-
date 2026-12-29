package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val isFromUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val messageType: String = "TEXT",
    val stickerId: String? = null,
    val selfieResName: String? = null,
    val voiceDurationSec: Int = 0,
    val voiceAudioPath: String? = null,
    val voiceStyle: String? = null,
    val moodTag: String? = null,
    val reactionEmoji: String? = null,
    val isSamplePreview: Boolean = false,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicLanguage: String? = null,
    val musicArtworkUrl: String? = null,
    val musicPreviewUrl: String? = null,
    val imagePath: String? = null,
    val reelUrl: String? = null,
    val reelCreator: String? = null,
    val reelTitle: String? = null,
    val reelThumbnailUrl: String? = null
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val detail: String,
    val category: String = "SPECIAL",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mood_logs")
data class MoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mood: String,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "companion_settings")
data class CompanionSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val vibe: String = "CARING",
    val currentMood: String = "HAPPY",
    val aanyaOwnMood: String = "PLAYFUL",
    val aanyaInnerThought: String = "Aaj balcony mein chai peene ka mann hai… aur tumse mast baatein karne ka!",
    val aanyaEnergy: Int = 78,
    val aanyaCloseness: Int = 45,
    val voiceName: String = "Leda",
    val voiceRate: Float = 1.0f,
    val voicePitch: Float = 1.0f
)
