package com.example.data.music

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private const val TAG = "MusicSearchService"

data class TrackSearchResult(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val previewUrl: String?,
    val genre: String,
    val trackViewUrl: String?,
    val source: String = "Global"
)

enum class MusicMoodFilter(
    val label: String,
    val emoji: String,
    val query: String
) {
    GLOBAL_TRENDING("Global", "🌍", "top global hits viral songs"),
    REELS_VIRAL("Reels Viral", "🎬", "instagram reels trending audio viral"),
    HINDI_HITS("Hindi", "🇮🇳", "trending bollywood hindi songs"),
    PUNJABI("Punjabi", "🔥", "trending punjabi songs diljit karan aujla"),
    HARYANVI("Haryanvi", "🥁", "haryanvi viral hits trending"),
    SOUTH_INDIAN("South", "🎶", "trending tamil telugu malayalam hits"),
    BHOJPURI("Bhojpuri", "💃", "bhojpuri trending dj hits"),
    ROMANTIC("Romantic", "💗", "romantic hindi love songs arijit shreya"),
    LOFI("Lo-Fi", "🌙", "hindi english lofi slowed reverb chill"),
    PHONK("Phonk", "⚡", "phonk drift reels viral music"),
    FEELS("Sad/Feels", "🥺", "sad emotional heartbreak songs"),
    KPOP("K-Pop", "✨", "trending kpop bts blackpink newjeans"),
    JPOP("J-Pop", "🌸", "japanese anime opening jpop hits"),
    LATIN("Latin", "🌴", "reggaeton latin pop bad bunny hits"),
    ARABIC("Arabic", "🕌", "trending arabic turkish pop songs"),
    RETRO("90s Classics", "📻", "90s bollywood classic evergreen songs"),
    ENGLISH_POP("English Pop", "🎧", "english pop indie hits billboard")
}

object MusicSearchService {
    suspend fun searchTracks(query: String, limit: Int = 20): List<TrackSearchResult> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isEmpty()) return@withContext emptyList()

            val encoded = URLEncoder.encode(clean, "UTF-8")
            val combined = coroutineScope {
                val itunesIn = async {
                    fetchItunes(
                        url = "https://itunes.apple.com/search?term=$encoded&country=IN&media=music&entity=song&limit=$limit",
                        sourceLabel = "iTunes IN"
                    )
                }
                val itunesUs = async {
                    fetchItunes(
                        url = "https://itunes.apple.com/search?term=$encoded&country=US&media=music&entity=song&limit=$limit",
                        sourceLabel = "iTunes"
                    )
                }
                val deezer = async {
                    fetchDeezer(
                        url = "https://api.deezer.com/search?q=$encoded&limit=$limit"
                    )
                }
                itunesIn.await() + deezer.await() + itunesUs.await()
            }

            // Deduplicate by normalized title + artist, prioritizing entries with playable 30s previews
            combined
                .groupBy { normalizeKey(it.title, it.artist) }
                .values
                .map { group ->
                    group.firstOrNull { !it.previewUrl.isNullOrBlank() && !it.artworkUrl.isNullOrBlank() }
                        ?: group.firstOrNull { !it.previewUrl.isNullOrBlank() }
                        ?: group.first()
                }
                .take(limit * 2)
        }

    private fun fetchItunes(url: String, sourceLabel: String): List<TrackSearchResult> {
        return try {
            val body = httpGet(url) ?: return emptyList()
            val root = JSONObject(body)
            val array = root.optJSONArray("results") ?: return emptyList()
            val list = mutableListOf<TrackSearchResult>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val trackName = obj.optString("trackName").trim()
                val artistName = obj.optString("artistName").trim()
                if (trackName.isEmpty() || artistName.isEmpty()) continue
                val trackId = "it_${obj.optLong("trackId", i.toLong())}"
                val rawArt = obj.optString("artworkUrl100").takeIf { it.isNotBlank() }
                val highResArt = rawArt?.replace("100x100bb", "400x400bb")
                val preview = obj.optString("previewUrl").takeIf { it.isNotBlank() }
                val genre = obj.optString("primaryGenreName", "Music")
                val viewUrl = obj.optString("trackViewUrl").takeIf { it.isNotBlank() }
                list.add(
                    TrackSearchResult(
                        id = trackId,
                        title = trackName,
                        artist = artistName,
                        artworkUrl = highResArt,
                        previewUrl = preview,
                        genre = genre,
                        trackViewUrl = viewUrl,
                        source = sourceLabel
                    )
                )
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "iTunes fetch failed", e)
            emptyList()
        }
    }

    private fun fetchDeezer(url: String): List<TrackSearchResult> {
        return try {
            val body = httpGet(url) ?: return emptyList()
            val root = JSONObject(body)
            val array = root.optJSONArray("data") ?: return emptyList()
            val list = mutableListOf<TrackSearchResult>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val artistObj = obj.optJSONObject("artist")
                val artistName = artistObj?.optString("name")?.trim().orEmpty()
                if (title.isEmpty() || artistName.isEmpty()) continue
                val id = "dz_${obj.optLong("id", i.toLong())}"
                val albumObj = obj.optJSONObject("album")
                val art = albumObj?.optString("cover_medium")?.takeIf { it.isNotBlank() }
                    ?: albumObj?.optString("cover")?.takeIf { it.isNotBlank() }
                val preview = obj.optString("preview").takeIf { it.isNotBlank() }
                val link = obj.optString("link").takeIf { it.isNotBlank() }
                list.add(
                    TrackSearchResult(
                        id = id,
                        title = title,
                        artist = artistName,
                        artworkUrl = art,
                        previewUrl = preview,
                        genre = "Global",
                        trackViewUrl = link,
                        source = "Deezer"
                    )
                )
            }
            list
        } catch (e: Exception) {
            Log.w(TAG, "Deezer fetch failed", e)
            emptyList()
        }
    }

    private fun httpGet(endpoint: String): String? {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_500
            readTimeout = 6_500
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) null
            else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun normalizeKey(title: String, artist: String): String {
        val cleanTitle = title.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        val cleanArtist = artist.lowercase(Locale.US).substringBefore(",").substringBefore("&")
            .replace(Regex("[^a-z0-9]"), "")
        return "${cleanTitle}_${cleanArtist}"
    }

    suspend fun findBestMatch(title: String, artist: String): TrackSearchResult? {
        val primary = searchTracks("$title $artist", limit = 4).firstOrNull()
        if (primary != null) return primary
        return searchTracks(title, limit = 3).firstOrNull()
    }

    fun buildFullSongSearchUri(title: String, artist: String): Uri {
        val q = URLEncoder.encode("$title $artist official audio", "UTF-8")
        return Uri.parse("https://www.youtube.com/results?search_query=$q")
    }
}
