package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val previewUrl: String = "",
    val localPath: String = "",
    val durationMs: Long = 0L,
    val source: String = "online", // "online", "offline", "device", "builtin"
    val isFullTrack: Boolean = true,
) {
    fun ytMusicSearchUrl(): String {
        val q = URLEncoder.encode("$title $artist".trim(), "UTF-8")
        return "https://music.youtube.com/search?q=$q"
    }
}

object MusicCatalogService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val PREFS = "evernia_music_prefs"
    private const val KEY_SAVED = "saved_tracks_json"
    private const val MIN_FULL_TRACK_SECONDS = 40L

    private val fallbackAudiusHosts = listOf(
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co",
    )

    @Volatile
    private var cachedAudiusHost: String? = null

    private fun resolveAudiusHosts(): List<String> {
        val discovered = runCatching {
            val req = Request.Builder()
                .url("https://api.audius.co")
                .header("User-Agent", "EverniaWorld/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length().coerceAtMost(4)) {
                        val h = arr.optString(i).trim().trimEnd('/')
                        if (h.startsWith("https://")) add(h)
                    }
                }
            }
        }.getOrDefault(emptyList())

        val combined = buildList {
            cachedAudiusHost?.let { add(it) }
            addAll(discovered)
            addAll(fallbackAudiusHosts)
        }.distinct()
        return combined
    }

    /**
     * Loads trending FULL-length tracks from Audius (zero 30s previews).
     */
    suspend fun loadTrendingFullMusic(limit: Int = 25): Result<List<MusicTrack>> =
        withContext(Dispatchers.IO) {
            fetchAcrossAudiusHosts("/v1/tracks/trending?app_name=EverniaWorld&time=week", limit)
                .map { it.shuffled() }
        }

    /**
     * Searches FULL-length streaming tracks ONLY (Audius open catalog).
     * Never mixes in 30-second preview clips.
     */
    suspend fun searchOnlineMusic(query: String, limit: Int = 30): Result<List<MusicTrack>> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isBlank()) return@withContext loadTrendingFullMusic(limit)
            val encoded = URLEncoder.encode(clean, "UTF-8")
            fetchAcrossAudiusHosts("/v1/tracks/search?query=$encoded&app_name=EverniaWorld", limit)
        }

    private fun fetchAcrossAudiusHosts(pathAndQuery: String, limit: Int): Result<List<MusicTrack>> {
        val hosts = resolveAudiusHosts()
        var lastError: Exception? = null
        for (host in hosts) {
            try {
                val url = "$host$pathAndQuery"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "EverniaWorld/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = Exception("Music server returned HTTP ${resp.code}")
                        return@use
                    }
                    val body = resp.body?.string().orEmpty()
                    val parsed = parseAudiusTracksJson(body, host, limit)
                    cachedAudiusHost = host
                    return Result.success(parsed)
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        return Result.failure(lastError ?: Exception("Unable to reach full-song catalog right now."))
    }

    internal fun parseAudiusTracksJson(jsonBody: String, host: String, limit: Int): List<MusicTrack> {
        val cleanHost = host.trimEnd('/')
        val arr = JSONObject(jsonBody).optJSONArray("data") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                if (size >= limit) break
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val title = o.optString("title").trim()
                val isStreamable = o.optBoolean("is_streamable", true)
                val durationSec = o.optLong("duration", 0L)
                // Strictly keep FULL-length streamable tracks only (exclude short teasers/clips)
                if (id.isBlank() || title.isBlank() || !isStreamable) continue
                if (durationSec in 1L until MIN_FULL_TRACK_SECONDS) continue
                val userObj = o.optJSONObject("user")
                val artist = userObj?.optString("name")?.trim().orEmpty().ifBlank { "Independent Artist" }
                val artObj = o.optJSONObject("artwork")
                val art = artObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                    ?: artObj?.optString("150x150").orEmpty()
                val genre = o.optString("genre").trim()
                add(
                    MusicTrack(
                        id = "audius_$id",
                        title = title,
                        artist = artist,
                        album = genre.ifBlank { "Full Track" },
                        artworkUrl = art,
                        previewUrl = "$cleanHost/v1/tracks/$id/stream?app_name=EverniaWorld",
                        durationMs = durationSec * 1000L,
                        source = "online",
                        isFullTrack = true,
                    )
                )
            }
        }
    }

    fun offlineDir(context: Context): File = File(context.filesDir, "offline_music").apply { mkdirs() }

    /**
     * Downloads a full-length open stream for offline listening inside EVERNIA WORLD.
     */
    suspend fun downloadTrackForOffline(context: Context, track: MusicTrack): Result<MusicTrack> =
        withContext(Dispatchers.IO) {
            if (track.previewUrl.isBlank()) {
                return@withContext Result.failure(Exception("No downloadable audio stream for this track."))
            }
            if (!track.isFullTrack) {
                return@withContext Result.failure(Exception("Only full-length songs can be saved offline."))
            }
            try {
                val safeId = track.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                val req = Request.Builder()
                    .url(track.previewUrl)
                    .header("User-Agent", "EverniaWorld/1.0")
                    .build()
                val target = client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception("Download failed (HTTP ${resp.code})"))
                    }
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    val ext = when {
                        contentType.contains("mpeg") || contentType.contains("mp3") -> "mp3"
                        contentType.contains("ogg") -> "ogg"
                        contentType.contains("wav") -> "wav"
                        else -> "mp3"
                    }
                    val file = File(offlineDir(context), "$safeId.$ext")
                    val stream = resp.body?.byteStream()
                        ?: return@withContext Result.failure(Exception("Empty audio response"))
                    FileOutputStream(file).use { out -> stream.copyTo(out) }
                    file
                }
                val saved = track.copy(localPath = target.absolutePath, source = "offline", isFullTrack = true)
                val current = loadOfflineTracks(context).filterNot { it.id == saved.id }
                saveOfflineMetadata(context, listOf(saved) + current)
                Result.success(saved)
            } catch (e: Exception) {
                Result.failure(Exception(e.message ?: "Could not save audio offline."))
            }
        }

    fun loadOfflineTracks(context: Context): List<MusicTrack> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SAVED, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val path = o.optString("localPath")
                    val isFull = o.optBoolean("isFullTrack", true)
                    // Exclude legacy 30s preview files from the full-songs-only library
                    if (isFull && path.isNotBlank() && File(path).exists()) {
                        add(
                            MusicTrack(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                artist = o.optString("artist"),
                                album = o.optString("album"),
                                artworkUrl = o.optString("artworkUrl"),
                                previewUrl = o.optString("previewUrl"),
                                localPath = path,
                                durationMs = o.optLong("durationMs", 0L),
                                source = "offline",
                                isFullTrack = true,
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun removeOfflineTrack(context: Context, trackId: String) {
        val current = loadOfflineTracks(context)
        current.firstOrNull { it.id == trackId }?.let { t ->
            if (t.localPath.isNotBlank()) runCatching { File(t.localPath).delete() }
        }
        saveOfflineMetadata(context, current.filterNot { it.id == trackId })
    }

    private fun saveOfflineMetadata(context: Context, tracks: List<MusicTrack>) {
        val arr = JSONArray()
        tracks.take(100).forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("artworkUrl", t.artworkUrl)
                    put("previewUrl", t.previewUrl)
                    put("localPath", t.localPath)
                    put("durationMs", t.durationMs)
                    put("isFullTrack", t.isFullTrack)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SAVED, arr.toString()).apply()
    }
}
