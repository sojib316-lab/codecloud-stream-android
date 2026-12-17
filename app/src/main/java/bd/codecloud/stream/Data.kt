package bd.codecloud.stream

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class StreamServer(
    val id: Int,
    val name: String,
    val url: String,
    val format: String,
    val playable: String
)

data class Channel(
    val id: Int,
    val name: String,
    val slug: String,
    val logo: String,
    val category: String,
    val description: String,
    val servers: List<StreamServer>
)

val Context.dataStore by preferencesDataStore(name = "stream_prefs")

object Prefs {
    val API_BASE = stringPreferencesKey("api_base")
    val WORKER_URL = stringPreferencesKey("worker_url")
    val LANG_BN = booleanPreferencesKey("lang_bn")
    val FAVORITES = stringSetPreferencesKey("favorites")
    val RECENT = stringPreferencesKey("recent") // comma-separated slugs, newest first
    val CACHE_CHANNELS = stringPreferencesKey("cache_channels")
    val CACHE_CATEGORIES = stringPreferencesKey("cache_categories")
    // Generic placeholder — each user sets their own server in Settings.
    const val DEFAULT_BASE = "https://your-server.example/stream"
}

class Store(private val context: Context) {
    val apiBase: Flow<String> = context.dataStore.data.map { it[Prefs.API_BASE] ?: Prefs.DEFAULT_BASE }
    val langBn: Flow<Boolean> = context.dataStore.data.map { it[Prefs.LANG_BN] ?: false }
    val favorites: Flow<Set<String>> = context.dataStore.data.map { it[Prefs.FAVORITES] ?: emptySet() }
    val recent: Flow<List<String>> = context.dataStore.data.map {
        (it[Prefs.RECENT] ?: "").split(",").filter { s -> s.isNotBlank() }
    }

    suspend fun setApiBase(v: String) = context.dataStore.edit { it[Prefs.API_BASE] = v.trim().trimEnd('/') }
    val workerUrl: Flow<String> = context.dataStore.data.map { it[Prefs.WORKER_URL] ?: "" }
    suspend fun setWorkerUrl(v: String) = context.dataStore.edit { it[Prefs.WORKER_URL] = v.trim().trimEnd('/') }
    suspend fun setLangBn(v: Boolean) = context.dataStore.edit { it[Prefs.LANG_BN] = v }

    suspend fun toggleFavorite(slug: String) = context.dataStore.edit {
        val cur = (it[Prefs.FAVORITES] ?: emptySet()).toMutableSet()
        if (!cur.add(slug)) cur.remove(slug)
        it[Prefs.FAVORITES] = cur
    }

    suspend fun addRecent(slug: String) = context.dataStore.edit {
        val cur = (it[Prefs.RECENT] ?: "").split(",").filter { s -> s.isNotBlank() && s != slug }
        it[Prefs.RECENT] = (listOf(slug) + cur).take(20).joinToString(",")
    }

    suspend fun saveCache(channelsJson: String, categoriesJson: String) = context.dataStore.edit {
        it[Prefs.CACHE_CHANNELS] = channelsJson
        it[Prefs.CACHE_CATEGORIES] = categoriesJson
    }

    suspend fun loadCache(): Pair<String?, String?> {
        val p = context.dataStore.data.first()
        return p[Prefs.CACHE_CHANNELS] to p[Prefs.CACHE_CATEGORIES]
    }
}

object Api {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    // Uses api.php?path= form: works on shared hosting even when pretty-URL
    // rewrite is unavailable (verified live 2026-12-16).
    private suspend fun get(base: String, path: String): String = withContext(Dispatchers.IO) {
        val url = base.trimEnd('/') + "/api.php?path=" + path
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}")
            resp.body?.string() ?: throw RuntimeException("Empty response")
        }
    }

    suspend fun fetchAll(base: String): Triple<List<Channel>, List<String>, Pair<String, String>> {
        val chJson = get(base, "channels")
        val catJson = get(base, "categories")
        return Triple(parseChannels(chJson), parseCategories(catJson), chJson to catJson)
    }

    /** If an Auto Sync Worker URL is set, play gw channels via the Worker
     *  (edge-cached resolve) instead of the PHP proxy. */
    var workerUrl: String = ""
    fun workerPlayUrl(url: String): String {
        val w = workerUrl.trim().trimEnd('/')
        if (w.isBlank()) return url
        val m = Regex("play\\.php\\?gw=([^&]+)").find(url) ?: return url
        return w + "/play.m3u8?c=" + m.groupValues[1]
    }

    fun parseChannels(json: String): List<Channel> {
        val arr = JSONObject(json).optJSONArray("channels") ?: JSONArray()
        val out = mutableListOf<Channel>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!o.optBoolean("enabled", true)) continue
            val servers = mutableListOf<StreamServer>()
            val sArr = o.optJSONArray("servers") ?: JSONArray()
            for (j in 0 until sArr.length()) {
                val s = sArr.optJSONObject(j) ?: continue
                val url = s.optString("url")
                if (url.isBlank()) continue
                servers += StreamServer(
                    id = s.optInt("id"),
                    name = s.optString("name").ifBlank { "Server ${j + 1}" },
                    url = workerPlayUrl(url),
                    format = if (url.contains("play.php?gw=", ignoreCase = true)) "hls"
                        else s.optString("format").ifBlank { detectFormat(url) },
                    playable = s.optString("playable")
                )
            }
            out += Channel(
                id = o.optInt("id"),
                name = o.optString("name"),
                slug = o.optString("slug").ifBlank { o.optInt("id").toString() },
                logo = o.optString("logo"),
                category = o.optString("category"),
                description = o.optString("description"),
                servers = servers
            )
        }
        return out
    }

    fun parseCategories(json: String): List<String> {
        val arr = JSONObject(json).optJSONArray("categories") ?: JSONArray()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }

    fun detectFormat(url: String): String {
        val u = url.lowercase()
        return when {
            u.startsWith("rtmp://") || u.startsWith("rtmps://") -> "rtmp"
            u.startsWith("rtsp://") -> "rtsp"
            u.startsWith("srt://") -> "srt"
            u.startsWith("udp://") || u.startsWith("rtp://") -> "udp"
            u.contains("play.php?gw=") -> "hls"
            u.contains("youtube.com") || u.contains("youtu.be") -> "youtube"
            u.contains("vimeo.com") -> "vimeo"
            u.contains(".m3u8") -> "hls"
            u.contains(".mpd") -> "dash"
            u.contains(".ts") || u.contains(".m2ts") -> "mpegts"
            u.contains(".flv") -> "flv"
            u.contains(".mkv") -> "mkv"
            u.contains(".avi") -> "avi"
            u.contains(".webm") -> "webm"
            u.contains(".mov") -> "mov"
            u.contains(".mp4") || u.contains(".m4v") -> "mp4"
            u.contains(".mp3") -> "mp3"
            u.contains(".aac") -> "aac"
            u.contains(".ogg") || u.contains(".oga") -> "ogg"
            u.contains(".wav") -> "wav"
            u.contains(".m3u") -> "m3u-playlist"
            else -> "unknown"
        }
    }
}
