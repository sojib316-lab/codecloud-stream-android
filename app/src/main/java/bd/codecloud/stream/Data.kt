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
    // Built-in Auto Sync source — app works out of the box, no setup.
    const val DEFAULT_WORKER = "https://codecloud-stream-sync.sojib316.workers.dev"
    const val DEFAULT_BASE = "https://api.codecloud.bd/stream"
}

class Store(private val context: Context) {
    val apiBase: Flow<String> = context.dataStore.data.map { it[Prefs.API_BASE] ?: Prefs.DEFAULT_BASE }
    val langBn: Flow<Boolean> = context.dataStore.data.map { it[Prefs.LANG_BN] ?: false }
    val favorites: Flow<Set<String>> = context.dataStore.data.map { it[Prefs.FAVORITES] ?: emptySet() }
    val recent: Flow<List<String>> = context.dataStore.data.map {
        (it[Prefs.RECENT] ?: "").split(",").filter { s -> s.isNotBlank() }
    }

    suspend fun setApiBase(v: String) = context.dataStore.edit { it[Prefs.API_BASE] = v.trim().trimEnd('/') }
    val workerUrl: Flow<String> = context.dataStore.data.map { it[Prefs.WORKER_URL]?.takeIf { v -> v.isNotBlank() } ?: Prefs.DEFAULT_WORKER }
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

    // Public backup playlists: if the configured server is unreachable,
    // the app still shows channels from these instead of an empty list.
    private val BACKUP_PLAYLISTS = listOf(
        "https://iptv-org.github.io/iptv/countries/bd.m3u",
        "https://iptv-org.github.io/iptv/languages/ben.m3u"
    )

    /** Out of the box: channels come from the built-in Auto Sync Worker
     *  (edge-cached playlist); if it is unreachable, public backup
     *  playlists are used. Users never configure a server. */
    suspend fun fetchAll(base: String): Triple<List<Channel>, List<String>, Pair<String, String>> {
        // Restored working path (pre-build.9): channels + play.php proxy
        // from the server, resolve+segments same server IP. Worker
        // playlist index playback was broken (502/still frame).
        val server = base.trim().trimEnd('/').takeIf { !it.contains("workers.dev") && it.isNotBlank() }
            ?: Prefs.DEFAULT_BASE
        try {
            val chJson = get(server, "channels")
            val channels = parseChannels(chJson)
            if (channels.isNotEmpty()) {
                val catJson = try { get(server, "categories") } catch (_: Exception) {
                    JSONObject().put("categories", JSONArray(
                        channels.map { it.category }.filter { it.isNotBlank() }.distinct())).toString()
                }
                return Triple(channels, parseCategories(catJson), chJson to catJson)
            }
        } catch (_: Exception) { /* fall through to backup playlists */ }
        return fetchBackup()
    }

    private fun pack(channels: List<Channel>): Triple<List<Channel>, List<String>, Pair<String, String>> {
        val categories = channels.map { it.category }.filter { it.isNotBlank() }.distinct()
        val arr = JSONArray()
        channels.forEach { ch ->
            val srv = JSONArray()
            ch.servers.forEach { s -> srv.put(JSONObject()
                .put("id", s.id).put("name", s.name).put("url", s.url)
                .put("format", s.format).put("playable", s.playable)) }
            arr.put(JSONObject().put("id", ch.id).put("name", ch.name)
                .put("slug", ch.slug).put("logo", ch.logo)
                .put("category", ch.category).put("description", ch.description)
                .put("enabled", true).put("servers", srv))
        }
        val chJson = JSONObject().put("channels", arr).toString()
        val catJson = JSONObject().put("categories", JSONArray(categories)).toString()
        return Triple(channels, categories, chJson to catJson)
    }

    private suspend fun fetchBackup(): Triple<List<Channel>, List<String>, Pair<String, String>> =
        withContext(Dispatchers.IO) {
            val channels = mutableListOf<Channel>()
            val seen = mutableSetOf<String>()
            for (url in BACKUP_PLAYLISTS) {
                try {
                    val req = Request.Builder().url(url).build()
                    val body = client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) "" else resp.body?.string() ?: ""
                    }
                    for (ch in parseM3u(body)) {
                        val key = ch.servers.firstOrNull()?.url ?: ch.slug
                        if (seen.add(key)) channels += ch
                    }
                } catch (_: Exception) { /* try next backup */ }
            }
            if (channels.isEmpty()) throw RuntimeException("Auto Sync and backup playlists unreachable")
            pack(channels)
        }

    /** Playlist play links carrying a token are resolved through the
     *  Auto Sync Worker; direct stream URLs pass through unchanged. */
    fun playUrl(line: String, worker: String = Prefs.DEFAULT_WORKER): String {
        val token = Regex("[?&](?:c|gw)=([^&\\s]+)").find(line)?.groupValues?.get(1)
        return if (token != null && (line.contains("/api/play") || line.contains("play.php") || line.contains("gw=")))
            worker.trimEnd('/') + "/play.m3u8?c=" + token else line
    }

    /** Regression fix (build.9/10): the Worker's /play.m3u8?c=<index>
     *  returns 502 for most channels (its fallback calls a wrong upstream
     *  endpoint), whereas previous builds played via a server-side proxy.
     *  The 502 body carries the upstream host + gw token, so resolve it
     *  directly from this device: the returned link is IP-bound to the
     *  caller, which is exactly this phone. Channels whose Worker
     *  playlist already works keep using it (segment URLs are unwrapped
     *  in the player). */
    suspend fun resolvePlayUrl(url: String): String = withContext(Dispatchers.IO) {
        if (!url.contains("/play.m3u8?c=") || url.contains("play.php")) return@withContext url
        try {
            val req = Request.Builder().url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) " +
                    "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36")
                .build()
            val (code, body) = client.newCall(req).execute().use { resp ->
                resp.code to (resp.body?.string() ?: "")
            }
            if (code in 200..299 && body.contains("#EXTM3U")) return@withContext url
            val m = Regex("""(https://[^/\\"]+)/hls\?c=([A-Za-z0-9_\-]+)""").find(body)
                ?: return@withContext url
            val host = m.groupValues[1]
            val token = m.groupValues[2]
            // Some upstream hosts exhaust their daily quota (429/1027);
            // the same token resolves on the sibling hosts, so try them.
            val candidates = (listOf(host) + listOf("e", "b", "c", "d").map {
                host.replace(Regex("limon-[a-z]\\."), "limon-$it.")
            }).distinct()
            for (candidate in candidates) {
                try {
                    val playReq = Request.Builder().url("$candidate/api/play?c=$token")
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) " +
                            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36")
                        .header("Origin", "https://limon-iptv-pro.pages.dev")
                        .header("Referer", "https://limon-iptv-pro.pages.dev/")
                        .build()
                    val resolved = client.newCall(playReq).execute().use { resp ->
                        if (!resp.isSuccessful) null
                        else JSONObject(resp.body?.string() ?: "")
                            .optString("url").takeIf { it.startsWith("https://") }
                    }
                    if (resolved != null) return@withContext resolved
                } catch (_: Exception) { /* try next host */ }
            }
            url
        } catch (_: Exception) {
            url
        }
    }

    fun parseM3u(content: String, worker: String = Prefs.DEFAULT_WORKER): List<Channel> {
        val out = mutableListOf<Channel>()
        var name = ""; var logo = ""; var group = ""
        for (raw in content.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF") -> {
                    logo = Regex("tvg-logo=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                    group = Regex("group-title=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                    name = line.substringAfterLast(',').trim()
                }
                line.startsWith("http") && name.isNotBlank() -> {
                    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-")
                        .trim('-').ifBlank { "channel" } + "-" + (out.size + 1)
                    out += Channel(
                        id = out.size + 1, name = name, slug = slug, logo = logo,
                        category = group.ifBlank { "Bangladesh" }, description = "",
                        servers = listOf(StreamServer(1, "Auto Sync", playUrl(line, worker),
                            if (playUrl(line, worker).contains("/play.m3u8")) "hls" else detectFormat(line), ""))
                    )
                    name = ""; logo = ""; group = ""
                }
            }
        }
        return out
    }

    /** If an Auto Sync Worker URL is set, play gw channels via the Worker
     *  (edge-cached resolve) instead of the PHP proxy. */
    var workerUrl: String = Prefs.DEFAULT_WORKER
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
                    url = url,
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
