package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CompanionDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int = 16): List<ChatMessageEntity>

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun getMessageCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET reactionEmoji = :emoji WHERE id = :messageId")
    suspend fun updateReaction(messageId: Long, emoji: String?)

    @Query("UPDATE chat_messages SET voiceAudioPath = :path, voiceDurationSec = :durationSec WHERE id = :messageId")
    suspend fun updateVoiceAudio(messageId: Long, path: String, durationSec: Int)

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM memories ORDER BY createdAt DESC, id DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY createdAt DESC LIMIT 12")
    suspend fun getRecentMemories(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("SELECT * FROM mood_logs ORDER BY timestamp DESC LIMIT 20")
    fun observeMoodLogs(): Flow<List<MoodLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodLog(log: MoodLogEntity): Long

    @Query("SELECT * FROM companion_settings WHERE id = 1")
    fun observeSettings(): Flow<CompanionSettingsEntity?>

    @Query("SELECT * FROM companion_settings WHERE id = 1")
    suspend fun getSettingsOnce(): CompanionSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: CompanionSettingsEntity)

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    suspend fun getAllMessagesOnce(): List<ChatMessageEntity>

    @Query("SELECT * FROM memories ORDER BY createdAt ASC, id ASC")
    suspend fun getAllMemoriesOnce(): List<MemoryEntity>

    @Query("SELECT * FROM mood_logs ORDER BY timestamp ASC, id ASC")
    suspend fun getAllMoodLogsOnce(): List<MoodLogEntity>
}
