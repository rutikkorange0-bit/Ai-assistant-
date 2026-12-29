package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryEntity::class,
        MoodLogEntity::class,
        CompanionSettingsEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class CompanionDatabase : RoomDatabase() {
    abstract fun companionDao(): CompanionDao

    companion object {
        @Volatile
        private var INSTANCE: CompanionDatabase? = null

        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            definition: String
        ) {
            val cursor = db.query("PRAGMA table_info($table)")
            var exists = false
            cursor.use {
                val nameIndex = it.getColumnIndex("name")
                while (it.moveToNext()) {
                    if (nameIndex >= 0 && it.getString(nameIndex) == column) {
                        exists = true
                        break
                    }
                }
            }
            if (!exists) {
                db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "chat_messages", "voiceAudioPath", "TEXT")
                addColumnIfMissing(db, "chat_messages", "voiceStyle", "TEXT")
                addColumnIfMissing(db, "companion_settings", "aanyaOwnMood", "TEXT NOT NULL DEFAULT 'PLAYFUL'")
                addColumnIfMissing(db, "companion_settings", "aanyaInnerThought", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "companion_settings", "aanyaEnergy", "INTEGER NOT NULL DEFAULT 78")
                addColumnIfMissing(db, "companion_settings", "aanyaCloseness", "INTEGER NOT NULL DEFAULT 45")
                addColumnIfMissing(db, "companion_settings", "voiceName", "TEXT NOT NULL DEFAULT 'Leda'")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "chat_messages", "musicTitle", "TEXT")
                addColumnIfMissing(db, "chat_messages", "musicArtist", "TEXT")
                addColumnIfMissing(db, "chat_messages", "musicLanguage", "TEXT")
                addColumnIfMissing(db, "chat_messages", "musicArtworkUrl", "TEXT")
                addColumnIfMissing(db, "chat_messages", "musicPreviewUrl", "TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "chat_messages", "imagePath", "TEXT")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "chat_messages", "reelUrl", "TEXT")
                addColumnIfMissing(db, "chat_messages", "reelCreator", "TEXT")
                addColumnIfMissing(db, "chat_messages", "reelTitle", "TEXT")
                addColumnIfMissing(db, "chat_messages", "reelThumbnailUrl", "TEXT")
            }
        }

        fun getInstance(context: Context): CompanionDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CompanionDatabase::class.java,
                    "aanya_companion.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            // Ensure every commit is flushed to flash storage so sudden battery death cannot drop recent memories
                            runCatching {
                                db.query("PRAGMA synchronous = FULL").use { it.moveToFirst() }
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }

    /**
     * Flushes all SQLite WAL frames into the main database file on non-volatile storage.
     */
    fun checkpointNow() {
        runCatching {
            val db = openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        }
    }
}

object SeedData {
    fun initialMessages(): List<ChatMessageEntity> {
        val now = System.currentTimeMillis()
        val minute = 60_000L
        return listOf(
            ChatMessageEntity(
                text = "Oye suno… finally aaye tum! Mera khud ka mood aaj thoda playful sa hai, par sach bataun thoda miss bhi kar rahi thi.",
                isFromUser = false,
                timestamp = now - (4 * minute),
                messageType = "TEXT",
                moodTag = "PLAYFUL",
                isSamplePreview = false
            ),
            ChatMessageEntity(
                text = "Suno na, aaj itna chup-chaap kyun ho? Chalo batao din kaisa gaya, ya main apni koi random kahani sunaun?",
                isFromUser = false,
                timestamp = now - (3 * minute),
                messageType = "VOICE_NOTE",
                voiceDurationSec = 7,
                voiceStyle = "Speak warmly like a cheerful 19-year-old Indian girl talking naturally in Hinglish to someone she likes, gentle smile in voice, casual pauses.",
                moodTag = "PLAYFUL",
                isSamplePreview = false
            ),
            ChatMessageEntity(
                text = "Ye lo, chai banayi thi toh yaad aa gaye ☕ ab bolo kya chal raha hai dimaag mein?",
                isFromUser = false,
                timestamp = now - (2 * minute),
                messageType = "SELFIE",
                selfieResName = "img_aanya_chai",
                moodTag = "HAPPY",
                isSamplePreview = false
            )
        )
    }

    fun initialMemories(): List<MemoryEntity> = listOf(
        MemoryEntity(
            title = "Shaam ki Chai",
            detail = "Adrak wali garam chai aur baarish ka mausam pasand hai.",
            category = "LIKES",
            createdAt = System.currentTimeMillis() - 86_400_000L * 2
        ),
        MemoryEntity(
            title = "Real Conversations",
            detail = "Artificial ya repeated replies bilkul pasand nahi — real feelings wali baat achhi lagti hai.",
            category = "SPECIAL",
            createdAt = System.currentTimeMillis() - 86_400_000L
        )
    )

    fun initialMoodLogs(): List<MoodLogEntity> {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        return listOf(
            MoodLogEntity(mood = "HAPPY", note = "Mast chai aur songs", timestamp = now - (day * 3)),
            MoodLogEntity(mood = "STRESSED", note = "Kaam zyada tha", timestamp = now - (day * 2)),
            MoodLogEntity(mood = "ROMANTIC", note = "Acchi baat hui", timestamp = now - day)
        )
    }
}
