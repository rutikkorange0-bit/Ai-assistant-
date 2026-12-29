package com.example.data.local

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "ChatHistoryBackup"
private const val BACKUP_FILE_NAME = "aanya_history_backup.json"
private const val BACKUP_BAK_NAME = "aanya_history_backup.bak.json"

/**
 * Maintains a power-loss-safe dual JSON mirror (primary + rotating .bak) with explicit
 * fsync() flushes inside app-private filesDir so chat history, memories, mood logs,
 * and companion state survive sudden battery death, restarts, updates, and Auto Backup.
 */
class ChatHistoryBackup(private val context: Context) {
    private val mutex = Mutex()
    private val backupFile: File
        get() = File(context.filesDir, BACKUP_FILE_NAME)
    private val backupBakFile: File
        get() = File(context.filesDir, BACKUP_BAK_NAME)

    suspend fun saveSnapshot(dao: CompanionDao): Boolean =
        withContext(Dispatchers.IO + NonCancellable) {
            mutex.withLock {
                try {
                    val messages = dao.getAllMessagesOnce()
                    val memories = dao.getAllMemoriesOnce()
                    val moodLogs = dao.getAllMoodLogsOnce()
                    val settings = dao.getSettingsOnce()

                    val root = JSONObject().apply {
                        put("version", 1)
                        put("savedAt", System.currentTimeMillis())
                        put("messages", JSONArray().apply {
                            messages.forEach { msg ->
                                put(JSONObject().apply {
                                    put("id", msg.id)
                                    put("text", msg.text)
                                    put("isFromUser", msg.isFromUser)
                                    put("timestamp", msg.timestamp)
                                    put("messageType", msg.messageType)
                                    putOpt("stickerId", msg.stickerId)
                                    putOpt("selfieResName", msg.selfieResName)
                                    put("voiceDurationSec", msg.voiceDurationSec)
                                    putOpt("voiceAudioPath", msg.voiceAudioPath)
                                    putOpt("voiceStyle", msg.voiceStyle)
                                    putOpt("moodTag", msg.moodTag)
                                    putOpt("reactionEmoji", msg.reactionEmoji)
                                    put("isSamplePreview", msg.isSamplePreview)
                                    putOpt("musicTitle", msg.musicTitle)
                                    putOpt("musicArtist", msg.musicArtist)
                                    putOpt("musicLanguage", msg.musicLanguage)
                                    putOpt("musicArtworkUrl", msg.musicArtworkUrl)
                                    putOpt("musicPreviewUrl", msg.musicPreviewUrl)
                                    putOpt("imagePath", msg.imagePath)
                                    putOpt("reelUrl", msg.reelUrl)
                                    putOpt("reelCreator", msg.reelCreator)
                                    putOpt("reelTitle", msg.reelTitle)
                                    putOpt("reelThumbnailUrl", msg.reelThumbnailUrl)
                                })
                            }
                        })
                        put("memories", JSONArray().apply {
                            memories.forEach { mem ->
                                put(JSONObject().apply {
                                    put("id", mem.id)
                                    put("title", mem.title)
                                    put("detail", mem.detail)
                                    put("category", mem.category)
                                    put("createdAt", mem.createdAt)
                                })
                            }
                        })
                        put("moodLogs", JSONArray().apply {
                            moodLogs.forEach { log ->
                                put(JSONObject().apply {
                                    put("id", log.id)
                                    put("mood", log.mood)
                                    put("note", log.note)
                                    put("timestamp", log.timestamp)
                                })
                            }
                        })
                        if (settings != null) {
                            put("settings", JSONObject().apply {
                                put("id", settings.id)
                                put("vibe", settings.vibe)
                                put("currentMood", settings.currentMood)
                                put("aanyaOwnMood", settings.aanyaOwnMood)
                                put("aanyaInnerThought", settings.aanyaInnerThought)
                                put("aanyaEnergy", settings.aanyaEnergy)
                                put("aanyaCloseness", settings.aanyaCloseness)
                                put("voiceName", settings.voiceName)
                                put("voiceRate", settings.voiceRate.toDouble())
                                put("voicePitch", settings.voicePitch.toDouble())
                            })
                        }
                    }

                    val payload = root.toString().toByteArray(Charsets.UTF_8)

                    // 1. Write & fsync the new snapshot to a temp file first.
                    val tmp = File(context.filesDir, "$BACKUP_FILE_NAME.tmp")
                    writeAndFsync(tmp, payload)

                    // 2. Preserve the previous valid primary as a rotating .bak mirror before replacing.
                    if (backupFile.exists() && backupFile.length() > 10L) {
                        val bakTmp = File(context.filesDir, "$BACKUP_BAK_NAME.tmp")
                        writeAndFsync(bakTmp, backupFile.readBytes())
                        replaceAtomically(bakTmp, backupBakFile)
                    }

                    // 3. Swap temp into primary atomically.
                    replaceAtomically(tmp, backupFile)

                    // 4. Mirror to .bak if it didn't exist yet.
                    if (!backupBakFile.exists() || backupBakFile.length() < 10L) {
                        val bakTmp = File(context.filesDir, "$BACKUP_BAK_NAME.tmp")
                        writeAndFsync(bakTmp, payload)
                        replaceAtomically(bakTmp, backupBakFile)
                    }
                    true
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to write history backup snapshot", e)
                    false
                }
            }
        }

    suspend fun archiveCurrentSnapshot(dao: CompanionDao) =
        withContext(Dispatchers.IO + NonCancellable) {
            saveSnapshot(dao)
            runCatching {
                if (backupFile.exists() && backupFile.length() > 10L) {
                    val archiveDir = File(context.filesDir, "history_archives").apply { mkdirs() }
                    val archive = File(archiveDir, "archive_${System.currentTimeMillis()}.json")
                    writeAndFsync(archive, backupFile.readBytes())
                }
            }
        }

    suspend fun restoreIfAvailable(dao: CompanionDao): Int =
        withContext(Dispatchers.IO + NonCancellable) {
            mutex.withLock {
                val candidates = buildList {
                    add(backupFile)
                    add(backupBakFile)
                    val archiveDir = File(context.filesDir, "history_archives")
                    archiveDir.listFiles()
                        ?.filter { it.isFile && it.name.endsWith(".json") }
                        ?.sortedByDescending { it.lastModified() }
                        ?.let { addAll(it) }
                }

                for (candidate in candidates) {
                    val restored = tryRestoreFromFile(candidate, dao)
                    if (restored > 0) return@withLock restored
                }
                0
            }
        }

    private suspend fun tryRestoreFromFile(file: File, dao: CompanionDao): Int {
        if (!file.exists() || file.length() < 10L) return 0
        return try {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val msgArray = root.optJSONArray("messages") ?: return 0
            if (msgArray.length() == 0) return 0

            for (i in 0 until msgArray.length()) {
                val o = msgArray.optJSONObject(i) ?: continue
                dao.insertMessage(
                    ChatMessageEntity(
                        id = o.optLong("id", 0L),
                        text = o.optString("text", ""),
                        isFromUser = o.optBoolean("isFromUser", false),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                        messageType = o.optString("messageType", "TEXT"),
                        stickerId = o.optNullableString("stickerId"),
                        selfieResName = o.optNullableString("selfieResName"),
                        voiceDurationSec = o.optInt("voiceDurationSec", 0),
                        voiceAudioPath = o.optNullableString("voiceAudioPath"),
                        voiceStyle = o.optNullableString("voiceStyle"),
                        moodTag = o.optNullableString("moodTag"),
                        reactionEmoji = o.optNullableString("reactionEmoji"),
                        isSamplePreview = o.optBoolean("isSamplePreview", false),
                        musicTitle = o.optNullableString("musicTitle"),
                        musicArtist = o.optNullableString("musicArtist"),
                        musicLanguage = o.optNullableString("musicLanguage"),
                        musicArtworkUrl = o.optNullableString("musicArtworkUrl"),
                        musicPreviewUrl = o.optNullableString("musicPreviewUrl"),
                        imagePath = o.optNullableString("imagePath"),
                        reelUrl = o.optNullableString("reelUrl"),
                        reelCreator = o.optNullableString("reelCreator"),
                        reelTitle = o.optNullableString("reelTitle"),
                        reelThumbnailUrl = o.optNullableString("reelThumbnailUrl")
                    )
                )
            }

            root.optJSONArray("memories")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    dao.insertMemory(
                        MemoryEntity(
                            id = o.optLong("id", 0L),
                            title = o.optString("title", ""),
                            detail = o.optString("detail", ""),
                            category = o.optString("category", "SPECIAL"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            root.optJSONArray("moodLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    dao.insertMoodLog(
                        MoodLogEntity(
                            id = o.optLong("id", 0L),
                            mood = o.optString("mood", "HAPPY"),
                            note = o.optString("note", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            root.optJSONObject("settings")?.let { s ->
                dao.upsertSettings(
                    CompanionSettingsEntity(
                        id = s.optInt("id", 1),
                        vibe = s.optString("vibe", "CARING"),
                        currentMood = s.optString("currentMood", "HAPPY"),
                        aanyaOwnMood = s.optString("aanyaOwnMood", "PLAYFUL"),
                        aanyaInnerThought = s.optString("aanyaInnerThought", ""),
                        aanyaEnergy = s.optInt("aanyaEnergy", 78),
                        aanyaCloseness = s.optInt("aanyaCloseness", 45),
                        voiceName = s.optString("voiceName", "Leda"),
                        voiceRate = s.optDouble("voiceRate", 1.0).toFloat(),
                        voicePitch = s.optDouble("voicePitch", 1.0).toFloat()
                    )
                )
            }

            msgArray.length()
        } catch (e: Exception) {
            Log.e(TAG, "Backup candidate ${file.name} unreadable, trying next fallback", e)
            0
        }
    }

    private fun writeAndFsync(target: File, data: ByteArray) {
        FileOutputStream(target).use { fos ->
            fos.write(data)
            fos.flush()
            fos.fd.sync()
        }
    }

    private fun replaceAtomically(source: File, destination: File) {
        if (!source.renameTo(destination)) {
            if (destination.exists()) destination.delete()
            source.renameTo(destination)
        }
    }

    fun getLastBackupTimestamp(): Long? = when {
        backupFile.exists() && backupFile.length() > 10L -> backupFile.lastModified()
        backupBakFile.exists() && backupBakFile.length() > 10L -> backupBakFile.lastModified()
        else -> null
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null
}
