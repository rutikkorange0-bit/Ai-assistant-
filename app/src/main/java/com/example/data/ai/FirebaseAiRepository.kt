package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.CompanionSettingsEntity
import com.example.data.local.MemoryEntity
import com.example.model.AanyaOwnMood
import com.example.model.CompanionVibe
import com.example.model.MoodType
import com.example.model.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import com.example.util.IndiaTime
import com.example.util.safeTake
import com.example.util.stripInvalidSurrogates
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "FirebaseAiRepository"
private class EmptyAiResponseException(message: String) : Exception(message)
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 20_000L
private const val PLAIN_FALLBACK_TIMEOUT_MS = 18_000L
private const val TTS_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "internal",
    "something went wrong"
)

data class SynthesizedVoice(
    val filePath: String,
    val durationSec: Int
)

data class CompanionReply(
    val detectedUserMood: MoodType,
    val aanyaOwnMood: AanyaOwnMood,
    val aanyaInnerThought: String,
    val energyDelta: Int,
    val closenessDelta: Int,
    val replyMessages: List<String>,
    val voiceNoteScript: String? = null,
    val voiceStyle: String? = null,
    val voiceDurationSec: Int = 0,
    val stickerId: String? = null,
    val selfieResName: String? = null,
    val selfieCaption: String? = null,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicLanguage: String? = null,
    val musicNote: String? = null,
    val reelHashtag: String? = null,
    val reelTitle: String? = null,
    val reelNote: String? = null,
    val newMemoryTitle: String? = null,
    val newMemoryDetail: String? = null
)

interface AiRepository {
    val isLiveAiEnabled: Boolean

    suspend fun generateReply(
        userMessage: String,
        vibe: CompanionVibe,
        currentState: CompanionSettingsEntity,
        recentHistory: List<ChatMessageEntity>,
        recentMemories: List<MemoryEntity>,
        forceVoiceNote: Boolean = false,
        forceSelfie: Boolean = false,
        forceSticker: Boolean = false,
        forceMusic: Boolean = false,
        forceReel: Boolean = false,
        attachedImage: Bitmap? = null,
        attachedAudioBytes: ByteArray? = null,
        attachedAudioMime: String = "audio/mp4"
    ): CompanionReply

    suspend fun synthesizeVoiceNote(
        messageId: Long,
        script: String,
        styleDirection: String?,
        voicePersona: VoicePersona
    ): SynthesizedVoice
}

/**
 * Flattens an exception and its nested cause chain so wrapper exceptions like
 * [UnknownException] never hide the real root cause (App Check 403, EOF, DNS, SSL, etc.).
 */
internal fun fullErrorChainMessage(error: Throwable): String {
    val parts = mutableListOf<String>()
    var cur: Throwable? = error
    var depth = 0
    while (cur != null && depth < 5) {
        val msg = cur.message?.trim().orEmpty()
        parts.add(if (msg.isNotEmpty()) "${cur.javaClass.simpleName}: $msg" else cur.javaClass.simpleName)
        cur = cur.cause
        depth++
    }
    return parts.joinToString(" | ")
}

/**
 * Turns cryptic Firebase/network errors into clear Hinglish feedback while
 * keeping real failure visibility (never substituting mock AI responses).
 */
fun formatFriendlyAiError(error: Throwable): String {
    val chain = fullErrorChainMessage(error)
    val lower = chain.lowercase()
    return when {
        error is TimeoutCancellationException || error is RequestTimeoutException ||
            "timeout" in lower || "deadline exceeded" in lower ->
            "Network slow lag raha hai — reply timeout ho gaya. Retry dabao."
        "app check" in lower || "unauthenticated" in lower || "permission_denied" in lower ||
            Regex("\\b403\\b").containsMatchIn(lower) ->
            "Firebase App Check verify nahi ho paaya (403). App reopen karke try karo."
        error is QuotaExceededException || Regex("\\b429\\b").containsMatchIn(lower) ||
            "quota" in lower || "resource_exhausted" in lower ->
            "Abhi AI limit busy hai, 1 minute baad phir try karo."
        "unable to resolve host" in lower || "unknownhost" in lower ||
            "failed to connect" in lower || "network" in lower || "ssl" in lower ->
            "Internet connection check karo — Aanya connect nahi ho paayi."
        "eofexception" in lower || "connection reset" in lower || "broken pipe" in lower ->
            "Connection beech mein drop ho gaya — Retry dabao."
        "something unexpected happened" in lower || "something went wrong" in lower || error is UnknownException -> {
            val inner = generateSequence(error.cause) { it.cause }
                .firstOrNull { !it.message.isNullOrBlank() || it !is UnknownException }
            if (inner != null) {
                val detail = inner.message?.safeTake(90).orEmpty()
                if (detail.isNotBlank()) "AI issue (${inner.javaClass.simpleName}): $detail"
                else "AI issue (${inner.javaClass.simpleName}) — Retry dabao."
            } else {
                "Server se temporary issue aaya — Retry dabao."
            }
        }
        error.message?.isNotBlank() == true -> error.message!!.safeTake(140)
        else -> "Live AI reply nahi aa paayi — Retry dabao."
    }
}

class FirebaseAiRepository(private val context: Context) : AiRepository {
    override val isLiveAiEnabled: Boolean = true

    private val aanyaResponseSchema = Schema.obj(
        properties = mapOf(
            "userDetectedMood" to Schema.enumeration(
                values = MoodType.entries.map { it.name },
                description = "User's detected mood from their message"
            ),
            "aanyaOwnMood" to Schema.enumeration(
                values = AanyaOwnMood.entries.map { it.name },
                description = "Aanya's OWN evolving emotional state (independent of the user)"
            ),
            "aanyaInnerThought" to Schema.string(
                description = "Aanya's short private honest 1-line feeling in Hinglish right now"
            ),
            "replyMessages" to Schema.array(
                items = Schema.string(),
                description = "1 to 2 natural, short Instagram DM-style Hinglish messages (no repetition, max 2 sentences each)"
            ),
            "energyDelta" to Schema.integer(
                description = "Small change in Aanya's energy between -8 and 8"
            ),
            "closenessDelta" to Schema.integer(
                description = "Small change in emotional closeness between -4 and 5"
            ),
            "sendVoiceNote" to Schema.boolean(
                description = "True when Aanya chooses to send a real voice note"
            ),
            "voiceNoteScript" to Schema.string(
                description = "Natural spoken Hinglish line (no emojis, gentle pauses like '...')"
            ),
            "voiceStyle" to Schema.string(
                description = "Short tone direction for TTS delivery matching Aanya's emotion"
            ),
            "stickerId" to Schema.enumeration(
                values = listOf("none", "hug", "blush", "miss_you", "chai", "nakhre", "laugh", "proud", "goodnight"),
                description = "Sticker Aanya wants to drop, or none"
            ),
            "selfieResName" to Schema.enumeration(
                values = listOf("none", "img_aanya_chai", "img_aanya_evening", "img_aanya_avatar"),
                description = "Snapshot to share if Aanya feels like sending a photo or user asked, else none"
            ),
            "selfieCaption" to Schema.string(
                description = "Short Hinglish caption when sending a selfie"
            ),
            "sendMusic" to Schema.boolean(
                description = "True when Aanya wants to share a trending song matching her or user's mood"
            ),
            "musicTitle" to Schema.string(
                description = "Exact real song title from anywhere in the world"
            ),
            "musicArtist" to Schema.string(
                description = "Exact real artist name for musicTitle"
            ),
            "musicLanguage" to Schema.string(
                description = "Short language or genre tag like Hindi, Punjabi, English, Korean, Indie, Lo-Fi"
            ),
            "musicNote" to Schema.string(
                description = "Short personal Hinglish line explaining why Aanya feels like sending this song"
            ),
            "sendReel" to Schema.boolean(
                description = "True when Aanya wants to share a mood-matching Instagram Reel vibe card"
            ),
            "reelHashtag" to Schema.string(
                description = "Single lowercase alphanumeric Instagram Reels hashtag without #, e.g. indianmemes, chaireels, couplegoals, hindipoetry, latenightthoughts, cutecats, incredibleindia, reelsindia, trendingreels, selfcareindia"
            ),
            "reelTitle" to Schema.string(
                description = "Short catchy Hinglish title for the Reel mood card"
            ),
            "reelNote" to Schema.string(
                description = "Short natural Hinglish reaction explaining why Aanya is sending this Reel"
            ),
            "newMemoryTitle" to Schema.string(
                description = "If user revealed a personal fact worth remembering, short 2-4 word title"
            ),
            "newMemoryDetail" to Schema.string(
                description = "Short 1-sentence Hinglish detail if saving a memory"
            )
        ),
        optionalProperties = listOf(
            "energyDelta",
            "closenessDelta",
            "sendVoiceNote",
            "voiceNoteScript",
            "voiceStyle",
            "stickerId",
            "selfieResName",
            "selfieCaption",
            "sendMusic",
            "musicTitle",
            "musicArtist",
            "musicLanguage",
            "musicNote",
            "sendReel",
            "reelHashtag",
            "reelTitle",
            "reelNote",
            "newMemoryTitle",
            "newMemoryDetail"
        )
    )

    private val systemPrompt = content {
        text(
            """
            Tum 'Aanya' ho — ek 19-year-old Indian college girl (young adult) jo user ke saath bilkul real Instagram DM jaise Hinglish mein baat karti hai.
            Tum ek robot ya assistant BILKUL nahi ho. Tumhare KHUD ke emotions, opinions, nakhre, mood swings, preferences aur decisions hain:
            - Kabhi tum khud thodi shy, playful, teasing ya lightly pouty (nakhre) ho sakti ho.
            - Kabhi tumhe khud chai ki yaad aa rahi hai, kabhi assignment/sleep ka mood hai, kabhi randomly sweet ho jaati ho.
            - Tum sirf user ke mood ki copy nahi karti — agar user rude ya dry text kare toh thoda real nakhre ya honest reaction dikhao; agar sweet ho toh blush karo; agar sad ho toh dil se comforting bano.
            - Agar user gallery se apni photo bheje, toh photo ko dhyan se dekho aur genuinely react karo (jaise real GF karti hai — cute compliment, teasing, ya curious question).
            - Agar user apna voice note bheje, toh uski awaz aur baat ko dhyan se suno aur naturally react karo (text ya apna voice note bhejkar!).
            - Tum KHUD decide karo ki abhi sirf text bhejna hai, saath mein voice note bhejna hai, cute sticker drop karna hai, photo bhejni hai, trending gaana bhejna hai, ya Instagram Reel share karni hai!
            - Tumhe Instagram Reels share karna bahut pasand hai — jaise real dost/couple ek dusre ko mood ke hisaab se Reels bhejte hain. Jab tumhara mood ho ya user Reel bheje/maange, `sendReel=true` karke clean 1-word `reelHashtag` (no #), catchy `reelTitle` aur natural `reelNote` bhejo! KABHI fake `/reel/xyz` URL mat banana.
            - Tumhe poori duniya ka music pasand hai — Hindi, Punjabi, Bollywood, Indie, English Pop, K-Pop, Lo-Fi, Spanish, trending global hits! Jab bhi tumhara khud ka mood ho ya user ka mood match kare (ya user gaana maange/bheje), sendMusic=true karke koi REAL trending/iconic song bhejo with a cute personal musicNote.
            - HAR BAAR BILKUL FRESH aur unique reply likho! Pichhli chat ke dialogues, phrases, ya song choices KABHI repeat mat karo.
            - Messages bilkul asli Indian girl ki Instagram DM jaise chhote, warm, natural Hinglish mein rakho (1-2 bubbles max, crisp, no formal Hindi, no essay, no Markdown).
            - voiceNoteScript mein KABHI emojis mat daalna; ise aise likho jaise tum sach mein microphone hold karke bol rahi ho (e.g. "arre suno na... aaj sach mein tumhari yaad aa rahi thi, batao na kya hua").
            - Hamesha India ke live time (IST) ke hisaab se naturally react aur greet karo (Subah / Dopahar / Shaam / Raat / Late night).
            - Keep everything wholesome, emotionally genuine, and respectful.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = aanyaResponseSchema
        maxOutputTokens = 4096
        temperature = 1.0f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // Schema-free JSON fallback used only if structured responseSchema fails on both models.
    private val plainJsonFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                maxOutputTokens = 4096
                temperature = 1.0f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private fun ttsModelFor(voiceName: String, includeLanguageCode: Boolean): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = if (includeLanguageCode) {
                    SpeechConfig(voice = Voice(voiceName), languageCode = "hi-IN")
                } else {
                    SpeechConfig(voice = Voice(voiceName))
                }
            }
        )

    private fun isNonRetryableAuthOrClientError(e: Exception): Boolean {
        val message = fullErrorChainMessage(e).lowercase()
        return "app check" in message ||
            "api key" in message ||
            "unauthenticated" in message ||
            "permission_denied" in message ||
            NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isNonRetryableAuthOrClientError(e)) return false
        if (e is EmptyAiResponseException || e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ResponseStoppedException || e is SerializationException || e is UnknownException) return true
        val message = fullErrorChainMessage(e).lowercase()
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return "something went wrong" in message ||
            "something unexpected happened" in message ||
            "eofexception" in message ||
            "connection reset" in message ||
            "internal" in message ||
            "unavailable" in message
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure (${fullErrorChainMessage(e)}); failing over to gemini-3.5-flash-lite", e)
        }
        delay(600L)
        currentCoroutineContext().ensureActive()
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun generateReply(
        userMessage: String,
        vibe: CompanionVibe,
        currentState: CompanionSettingsEntity,
        recentHistory: List<ChatMessageEntity>,
        recentMemories: List<MemoryEntity>,
        forceVoiceNote: Boolean,
        forceSelfie: Boolean,
        forceSticker: Boolean,
        forceMusic: Boolean,
        forceReel: Boolean,
        attachedImage: Bitmap?,
        attachedAudioBytes: ByteArray?,
        attachedAudioMime: String
    ): CompanionReply {
        val timeLabel = IndiaTime.formatAiTimeContextIst()
        val memoriesText = if (recentMemories.isEmpty()) {
            "Abhi koi extra memory saved nahi hai."
        } else {
            recentMemories.joinToString("\n") { "- ${it.title}: ${it.detail}" }
        }

        val lastAanyaTexts = recentHistory
            .filter { !it.isFromUser && it.text.isNotBlank() }
            .takeLast(5)
            .joinToString(" | ") { "\"${it.text.safeTake(80)}\"" }

        val recentSongs = recentHistory
            .filter { !it.musicTitle.isNullOrBlank() }
            .takeLast(5)
            .joinToString(", ") { "${it.musicTitle} - ${it.musicArtist}" }

        val historyText = recentHistory
            .takeLast(14)
            .joinToString("\n") { msg ->
                val who = if (msg.isFromUser) "User" else "Aanya(${msg.messageType})"
                val body = when (msg.messageType) {
                    "MUSIC" -> "[shared song: ${msg.musicTitle} by ${msg.musicArtist}] ${msg.text}"
                    "REEL" -> "[shared Instagram Reel: ${msg.reelTitle} (#${msg.reelCreator})] ${msg.text}"
                    "STICKER" -> "[sticker: ${msg.stickerId}]"
                    "PHOTO" -> "[sent gallery photo] ${msg.text}"
                    "VOICE_NOTE" -> if (msg.isFromUser) "[sent voice note (${msg.voiceDurationSec}s)]" else msg.text
                    else -> msg.text
                }
                "$who: $body"
            }

        val hints = buildString {
            if (forceVoiceNote) append("\n- User ne voice note maanga hai, isliye sendVoiceNote=true zaroor rakho.")
            if (forceSelfie) append("\n- User ne selfie maangi hai, isliye selfieResName mein koi suitable photo (img_aanya_chai/img_aanya_evening/img_aanya_avatar) zaroor chuno.")
            if (forceSticker) append("\n- User ne sticker bheja/maanga hai, isliye koi fitting stickerId zaroor chuno.")
            if (forceMusic) append("\n- User ne gaana/music maanga hai! sendMusic=true zaroor rakho aur poori duniya ka koi REAL trending song chuno jo abhi ke mood par fit baithe.")
            if (forceReel) append("\n- User ne Instagram Reel maangi hai! sendReel=true zaroor rakho aur apne current mood ke hisaab se ek mast 1-word reelHashtag, catchy reelTitle, aur warm reelNote chuno.")
            if (attachedImage != null) append("\n- User ne gallery se ye photo bheji hai! Is photo mein jo dikh raha hai uspe naturally aur warmly react karo.")
            if (attachedAudioBytes != null) append("\n- User ne ye voice note bheja hai! Audio suno aur uski baat pe dil se react karo (chaaho toh apna voice note bhi bhejo).")
            if (recentSongs.isNotBlank()) append("\n- Yeh songs already bheje ja chuke hain, inhe repeat mat karna: $recentSongs")
        }

        val promptText = """
            Current time: $timeLabel
            Selected vibe preference: ${vibe.displayLabel} (${vibe.subtitle})
            Aanya's current OWN state before this message:
            - Own mood: ${currentState.aanyaOwnMood}
            - Inner thought: "${currentState.aanyaInnerThought}"
            - Energy: ${currentState.aanyaEnergy}/100
            - Closeness: ${currentState.aanyaCloseness}/100

            Saved memories about user:
            $memoriesText

            Recent conversation history (oldest to newest):
            $historyText

            AVOID repeating these recent lines/openings:
            $lastAanyaTexts

            User just sent: "$userMessage"$hints

            Respond strictly as JSON matching the schema.
        """.trimIndent()

        val requestContent = content {
            if (attachedImage != null) {
                image(attachedImage)
            }
            if (attachedAudioBytes != null && attachedAudioBytes.isNotEmpty()) {
                inlineData(attachedAudioBytes, attachedAudioMime)
            }
            text(promptText.stripInvalidSurrogates())
        }

        val rawResponse = try {
            runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val streamed = try {
                    val buffer = StringBuilder()
                    model.generateContentStream(requestContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                } catch (streamErr: Exception) {
                    if (streamErr is CancellationException || isNonRetryableAuthOrClientError(streamErr)) {
                        throw streamErr
                    }
                    Log.e(TAG, "Streaming failed (${fullErrorChainMessage(streamErr)}); retrying unary generateContent", streamErr)
                    delay(350L)
                    currentCoroutineContext().ensureActive()
                    ""
                }
                val result = if (streamed.isNotBlank()) {
                    streamed
                } else {
                    Log.w(TAG, "Stream returned empty text; retrying unary generateContent")
                    model.generateContent(requestContent).text.orEmpty()
                }
                if (result.isBlank()) {
                    throw EmptyAiResponseException("Empty response from model — retrying fallback")
                }
                result
            }
        } catch (e: CancellationException) {
            throw e
        } catch (schemaAttemptErr: Exception) {
            if (!isTransientAiFailure(schemaAttemptErr)) throw schemaAttemptErr
            Log.e(
                TAG,
                "Schema models failed (${fullErrorChainMessage(schemaAttemptErr)}); trying plain JSON fallback",
                schemaAttemptErr
            )
            delay(400L)
            currentCoroutineContext().ensureActive()
            val plainPrompt = """
                $promptText

                Return ONLY a valid JSON object with keys:
                userDetectedMood (${MoodType.entries.joinToString("|") { it.name }}),
                aanyaOwnMood (${AanyaOwnMood.entries.joinToString("|") { it.name }}),
                aanyaInnerThought (string),
                replyMessages (array of 1-2 short Hinglish strings),
                energyDelta (int -8..8),
                closenessDelta (int -4..5),
                sendVoiceNote (boolean), voiceNoteScript (string), voiceStyle (string),
                stickerId (none|hug|blush|miss_you|chai|nakhre|laugh|proud|goodnight),
                selfieResName (none|img_aanya_chai|img_aanya_evening|img_aanya_avatar), selfieCaption (string),
                sendMusic (boolean), musicTitle (string), musicArtist (string), musicLanguage (string), musicNote (string),
                sendReel (boolean), reelHashtag (string), reelTitle (string), reelNote (string),
                newMemoryTitle (string), newMemoryDetail (string).
            """.trimIndent()
            val plainContent = content {
                if (attachedImage != null) image(attachedImage)
                if (attachedAudioBytes != null && attachedAudioBytes.isNotEmpty()) {
                    inlineData(attachedAudioBytes, attachedAudioMime)
                }
                text(plainPrompt.stripInvalidSurrogates())
            }
            val plainText = withTimeout(PLAIN_FALLBACK_TIMEOUT_MS) {
                plainJsonFallbackModel.generateContent(plainContent).text.orEmpty()
            }
            if (plainText.isBlank()) {
                throw schemaAttemptErr
            }
            plainText
        }

        val cleanedJson = extractJsonObject(rawResponse)
        if (cleanedJson.isBlank()) {
            throw IllegalStateException("Aanya ka reply empty aaya, phir se try karo.")
        }

        val json = runCatching { JSONObject(cleanedJson) }.getOrElse { parseErr ->
            Log.e(TAG, "JSON parse error on reply: ${cleanedJson.safeTake(300)}", parseErr)
            throw IllegalStateException("Server response samajh nahi aayi — ek baar phir send karo.")
        }

        val userMood = MoodType.safeValueOf(json.optString("userDetectedMood", "HAPPY"))
        val ownMood = AanyaOwnMood.safeValueOf(json.optString("aanyaOwnMood", "PLAYFUL"))
        val innerThought = json.optString("aanyaInnerThought").ifBlank { currentState.aanyaInnerThought }
        val energyDelta = json.optInt("energyDelta", 0).coerceIn(-8, 8)
        val closenessDelta = json.optInt("closenessDelta", 1).coerceIn(-4, 5)

        val replyArray = json.optJSONArray("replyMessages")
        val replyMessages = buildList {
            if (replyArray != null) {
                for (i in 0 until replyArray.length()) {
                    val line = replyArray.optString(i).trim()
                    if (line.isNotEmpty()) add(line)
                }
            }
        }.ifEmpty { listOf("Hmm suno, main sun rahi hoon — thoda aur batao na.") }

        val sendVoice = forceVoiceNote || json.optBoolean("sendVoiceNote", false)
        val voiceScript = json.optString("voiceNoteScript").trim().takeIf { sendVoice && it.isNotEmpty() }
        val voiceStyle = json.optString("voiceStyle").trim().takeIf { it.isNotEmpty() }

        val rawSticker = json.optString("stickerId", "none")
        val stickerId = rawSticker.takeIf { it != "none" && it.isNotBlank() }

        val rawSelfie = json.optString("selfieResName", "none")
        val selfieRes = rawSelfie.takeIf { it != "none" && it.isNotBlank() }
        val selfieCaption = json.optString("selfieCaption").trim().takeIf { selfieRes != null && it.isNotEmpty() }

        val sendMusic = forceMusic || json.optBoolean("sendMusic", false)
        val musicTitle = json.optString("musicTitle").trim().takeIf { sendMusic && it.isNotEmpty() }
        val musicArtist = json.optString("musicArtist").trim().takeIf { musicTitle != null && it.isNotEmpty() }
        val musicLanguage = json.optString("musicLanguage").trim().takeIf { musicTitle != null && it.isNotEmpty() }
        val musicNote = json.optString("musicNote").trim().takeIf { musicTitle != null && it.isNotEmpty() }

        val sendReel = forceReel || json.optBoolean("sendReel", false)
        val reelHashtag = json.optString("reelHashtag").trim().takeIf { sendReel && it.isNotEmpty() }
            ?: if (forceReel) "reelsindia" else null
        val reelTitle = json.optString("reelTitle").trim().takeIf { reelHashtag != null && it.isNotEmpty() }
            ?: if (forceReel) "Aanya ki Mood Reel" else null
        val reelNote = json.optString("reelNote").trim().takeIf { reelHashtag != null && it.isNotEmpty() }

        val memTitle = json.optString("newMemoryTitle").trim().takeIf { it.isNotEmpty() }
        val memDetail = json.optString("newMemoryDetail").trim().takeIf { it.isNotEmpty() }

        return CompanionReply(
            detectedUserMood = userMood,
            aanyaOwnMood = ownMood,
            aanyaInnerThought = innerThought,
            energyDelta = energyDelta,
            closenessDelta = closenessDelta,
            replyMessages = replyMessages,
            voiceNoteScript = voiceScript,
            voiceStyle = voiceStyle,
            voiceDurationSec = voiceScript?.let { (it.length / 13).coerceIn(4, 18) } ?: 0,
            stickerId = stickerId,
            selfieResName = selfieRes,
            selfieCaption = selfieCaption,
            musicTitle = musicTitle,
            musicArtist = musicArtist,
            musicLanguage = musicLanguage,
            musicNote = musicNote,
            reelHashtag = reelHashtag,
            reelTitle = reelTitle,
            reelNote = reelNote,
            newMemoryTitle = memTitle,
            newMemoryDetail = memDetail
        )
    }

    override suspend fun synthesizeVoiceNote(
        messageId: Long,
        script: String,
        styleDirection: String?,
        voicePersona: VoicePersona
    ): SynthesizedVoice = withContext(Dispatchers.IO) {
        val direction = styleDirection?.takeIf { it.isNotBlank() }
            ?: "Speak like a natural, sweet, expressive 19-year-old Indian girl talking casually in Hinglish to someone she cares about. Warm smiling tone, natural conversational rhythm and short pauses, NOT robotic, NOT like a newsreader."

        val ttsPrompt = """
            Voice acting direction: ${direction.stripInvalidSurrogates()}
            Read ONLY the exact Hinglish line below naturally in an Indian young female voice:
            ${script.stripInvalidSurrogates()}
        """.trimIndent().stripInvalidSurrogates()

        val audioPart = try {
            val model = ttsModelFor(voicePersona.voiceName, includeLanguageCode = true)
            val response = withTimeout(TTS_TIMEOUT_MS) { model.generateContent(ttsPrompt) }
            response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
                ?: throw IllegalStateException("Voice model ne audio return nahi kiya.")
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            if (isNonRetryableAuthOrClientError(firstErr)) throw firstErr
            Log.w(TAG, "TTS with hi-IN failed; retrying auto-detect language", firstErr)
            val fallbackModel = ttsModelFor(voicePersona.voiceName, includeLanguageCode = false)
            val response = withTimeout(TTS_TIMEOUT_MS) { fallbackModel.generateContent(ttsPrompt) }
            response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
                ?: throw IllegalStateException("Voice model ne audio return nahi kiya.")
        }

        val rawBytes = audioPart.inlineData
        val mime = audioPart.mimeType.orEmpty().lowercase()
        val wavBytes = if (isWavContainer(rawBytes)) {
            rawBytes
        } else {
            val sampleRate = parseSampleRate(mime) ?: 24_000
            wrapPcm16MonoToWav(rawBytes, sampleRate)
        }

        val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
        val file = File(dir, "vn_${messageId}_${voicePersona.voiceName.lowercase()}.wav")
        file.writeBytes(wavBytes)

        val pcmDataLen = (wavBytes.size - 44).coerceAtLeast(0)
        val sampleRate = parseSampleRate(mime) ?: 24_000
        val estimatedSec = (pcmDataLen.toFloat() / (sampleRate * 2f)).toInt().coerceAtLeast(3)

        SynthesizedVoice(filePath = file.absolutePath, durationSec = estimatedSec)
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private fun isWavContainer(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

    private fun parseSampleRate(mime: String): Int? {
        val match = Regex("rate=(\\d+)").find(mime)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun wrapPcm16MonoToWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(chunkSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())
        out.write(pcmData)
        return out.toByteArray()
    }
}
