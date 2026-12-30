package com.example.media

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.util.safeTake
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "ReelLinkHelper"

data class ReelPreviewMetadata(
    val url: String,
    val creator: String,
    val title: String,
    val thumbnailUrl: String?
)

enum class ReelMoodPack(
    val label: String,
    val emoji: String,
    val hashtag: String,
    val defaultTitle: String,
    val defaultNote: String
) {
    FUNNY("Funny", "😂", "indianmemes", "Relatable Indian Meme Reels", "Ye funny reels dekh ke mood fresh ho jayega 😂"),
    ROMANTIC("Cute", "💗", "couplegoals", "Cute Couple Moment Reels", "Ye cute wali reels mujhe tumhari yaad dilati hain 💗"),
    CHAI("Chai Vibe", "☕", "chaireels", "Chai & Barish Reels", "Garam chai aur baarish wali vibe ☕"),
    FEELS("Feels", "🥺", "hindipoetry", "Deep Hindi Shayari Reels", "Thoda dil ko chhoone wali lines 🥺"),
    TRENDING("Trending", "🔥", "reelsindia", "India Trending Reels", "Abhi ye trend bilkul viral chal raha hai 🔥"),
    LATE_NIGHT("Late Night", "🌙", "latenightthoughts", "Late Night Chill Reels", "Raat ke 12 baje wali peaceful vibe 🌙"),
    SONG_EDIT("Song Edits", "🎵", "trendingreels", "Aesthetic Music Edit Reels", "Iska background song aur edit mast hai 🎵"),
    CUTE_PETS("Cute Pets", "🐱", "cutecats", "Adorable Cat & Puppy Reels", "Stress khatam karne ke liye cutest reels 🐱"),
    TRAVEL("Travel", "🏔️", "incredibleindia", "Dreamy India Travel Reels", "Kabhi yahan saath ghoomne chalein? 🏔️"),
    POSITIVE("Positivity", "✨", "selfcareindia", "Good Vibes Only Reels", "Aaj ke din ke liye thodi positive energy ✨")
}

object ReelLinkHelper {
    private val safeTagRegex = Regex("[^a-z0-9]")

    fun buildHashtagReelUrl(rawTag: String): String {
        val clean = rawTag.lowercase().replace(safeTagRegex, "").take(36)
            .ifBlank { "reelsindia" }
        return "https://www.instagram.com/explore/tags/$clean/"
    }

    fun cleanTagName(rawTag: String): String =
        rawTag.lowercase().replace(safeTagRegex, "").take(30).ifBlank { "reelsindia" }

    private val urlRegex = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val ogTitleRegex = Regex(
        """<meta[^>]+(?:property|name)=["']og:title["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val ogImageRegex = Regex(
        """<meta[^>]+(?:property|name)=["']og:image["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val handleRegex = Regex("""@([A-Za-z0-9_.]{2,30})""")

    fun extractSupportedUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val match = urlRegex.findAll(rawText)
            .map { it.value.trimEnd('.', ',', ')', ']') }
            .firstOrNull { isValidShareUrl(it) }
        return match
    }

    fun isValidShareUrl(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        val host = parsed.host?.lowercase() ?: return false
        return host.contains("instagram.com") ||
            host.contains("instagr.am") ||
            host.contains("youtube.com") ||
            host.contains("youtu.be")
    }

    fun isInstagramReelUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("instagram.com/reel") ||
            lower.contains("instagram.com/reels") ||
            lower.contains("instagram.com/share/reel") ||
            lower.contains("instagram.com/p/") ||
            lower.contains("instagr.am/")
    }

    fun normalizeHttpsUrl(url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://")
            else -> "https://$trimmed"
        }
    }

    suspend fun fetchPreview(
        rawUrl: String,
        fallbackCreator: String = "",
        fallbackNote: String = ""
    ): ReelPreviewMetadata = withContext(Dispatchers.IO) {
        val safeUrl = normalizeHttpsUrl(rawUrl)
        val defaultCreator = fallbackCreator.trim()
            .removePrefix("@")
            .takeIf { it.isNotBlank() }
            ?: guessPlatformCreator(safeUrl)
        val defaultTitle = fallbackNote.trim().takeIf { it.isNotBlank() }
            ?: if (isInstagramReelUrl(safeUrl)) "Instagram Reel" else "Shared Video"

        try {
            val conn = (URL(safeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 5_000
                readTimeout = 5_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (compatible; AanyaPreview/1.0)"
                )
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext ReelPreviewMetadata(safeUrl, defaultCreator, defaultTitle, null)
            }
            // Read only head chunk (up to 64 KB) for OpenGraph tags
            val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buf = CharArray(65_536)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else ""
            }
            conn.disconnect()

            val ogTitle = ogTitleRegex.find(html)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(it).trim() }
                ?.takeIf { it.isNotBlank() && !it.equals("Instagram", ignoreCase = true) }

            val ogImage = ogImageRegex.find(html)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(it).trim() }
                ?.takeIf { it.startsWith("https://", ignoreCase = true) }

            val extractedCreator = fallbackCreator.trim().removePrefix("@").takeIf { it.isNotBlank() }
                ?: ogTitle?.let { handleRegex.find(it)?.groupValues?.getOrNull(1) }
                ?: defaultCreator

            val finalTitle = ogTitle ?: defaultTitle
            ReelPreviewMetadata(
                url = safeUrl,
                creator = extractedCreator,
                title = finalTitle.safeTake(120),
                thumbnailUrl = ogImage
            )
        } catch (e: Exception) {
            Log.d(TAG, "OG preview unavailable for $safeUrl, using clean card fallback")
            ReelPreviewMetadata(safeUrl, defaultCreator, defaultTitle, null)
        }
    }

    private fun guessPlatformCreator(url: String): String = when {
        url.contains("instagram.com", ignoreCase = true) || url.contains("instagr.am", ignoreCase = true) ->
            "instagram.reel"
        url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true) ->
            "youtube.shorts"
        else -> "shared.reel"
    }

    private fun decodeHtmlEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#x2022;", "•")

    fun buildOpenReelsHomeUri(): Uri = Uri.parse("https://www.instagram.com/reels/")
}
