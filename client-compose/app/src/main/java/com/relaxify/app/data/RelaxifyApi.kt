package com.relaxify.app.data

import android.content.Context
import com.relaxify.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class RelaxifyApi(context: Context) {
    private val prefs = context.getSharedPreferences("relaxify_prefs", Context.MODE_PRIVATE)
    private val baseUrl = BuildConfig.API_BASE_URL.trimEnd('/')
    private val suggestCache = object : LinkedHashMap<String, Pair<Long, List<String>>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, List<String>>>?): Boolean = size > 100
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun getToken(): String? = prefs.getString("rx_token", null)
    fun saveToken(token: String?) {
        prefs.edit().apply {
            if (token == null) remove("rx_token") else putString("rx_token", token)
        }.apply()
    }

    fun getCachedUser(): User? {
        val raw = prefs.getString("rx_user", null) ?: return null
        return runCatching {
            val j = JSONObject(raw)
            User(j.optString("id"), j.optString("name"), j.optString("email"))
        }.getOrNull()
    }

    fun saveCachedUser(user: User?) {
        prefs.edit().apply {
            if (user == null) remove("rx_user")
            else putString("rx_user", JSONObject().apply {
                put("id", user.id)
                put("name", user.name)
                put("email", user.email)
            }.toString())
        }.apply()
    }

    fun hasLanded(): Boolean = prefs.getBoolean("rx_landed", false)
    fun setLanded(v: Boolean) = prefs.edit().putBoolean("rx_landed", v).apply()

    private fun trackToJson(t: Track): JSONObject = JSONObject().apply {
        put("videoId", t.videoId)
        put("title", t.title)
        put("channel", t.channel)
        put("thumbnail", t.thumbnail)
        put("duration", t.duration)
    }

    fun getRecentPlayed(): List<Track> {
        val raw = prefs.getString("rx_recent_played", null) ?: return emptyList()
        return runCatching { parseTracks(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveRecentPlayed(tracks: List<Track>) {
        val arr = JSONArray()
        tracks.take(20).forEach { arr.put(trackToJson(it)) }
        prefs.edit().putString("rx_recent_played", arr.toString()).apply()
    }

    fun getCachedHomeSections(): Map<String, List<Track>> {
        val raw = prefs.getString("rx_home_sections", null) ?: return emptyMap()
        return runCatching {
            val j = JSONObject(raw)
            val map = linkedMapOf<String, List<Track>>()
            j.keys().forEach { k -> map[k] = parseTracks(j.optJSONArray(k)) }
            map
        }.getOrDefault(emptyMap())
    }

    private fun saveCachedHomeSections(sections: Map<String, List<Track>>) {
        val j = JSONObject()
        sections.forEach { (k, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(trackToJson(it)) }
            j.put(k, arr)
        }
        prefs.edit().putString("rx_home_sections", j.toString()).apply()
    }

    fun getCachedRecommendations(): List<Track> {
        val raw = prefs.getString("rx_recommendations", null) ?: return emptyList()
        return runCatching { parseTracks(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    private fun saveCachedRecommendations(tracks: List<Track>) {
        val arr = JSONArray()
        tracks.forEach { arr.put(trackToJson(it)) }
        prefs.edit().putString("rx_recommendations", arr.toString()).apply()
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private suspend fun requestJson(
        path: String,
        method: String = "GET",
        body: JSONObject? = null
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val builder = Request.Builder()
                .url("$baseUrl$path")
                .header("Content-Type", "application/json")
                .header("X-App-Version", BuildConfig.APP_VERSION_CODE.toString())
            getToken()?.let { builder.header("Authorization", "Bearer $it") }

            if (method == "POST" || method == "PUT") {
                val rb = (body?.toString() ?: "{}").toRequestBody("application/json".toMediaType())
                builder.method(method, rb)
            } else if (method == "DELETE") {
                builder.delete()
            } else {
                builder.get()
            }

            httpClient.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = if (raw.isNotBlank()) runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject() else JSONObject()
                if (!resp.isSuccessful) {
                    val err = json.optString("error").ifBlank { "Request failed (${resp.code})" }
                    throw ApiException(resp.code, err)
                }
                json
            }
        }
    }

    class ApiException(val code: Int, message: String) : Exception(message)

    private fun formatDuration(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.contains(":")) return clean
        val secs = clean.toIntOrNull() ?: return clean
        if (secs <= 0) return ""
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private fun parseTracks(arr: JSONArray?): List<Track> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val vid = o.optString("videoId").ifBlank { o.optString("video_id") }.ifBlank { return@mapNotNull null }
            Track(
                videoId = vid,
                title = o.optString("title", "Unknown Title"),
                channel = o.optString("channel", o.optString("artist", "")),
                thumbnail = o.optString("thumbnail").ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" },
                duration = formatDuration(o.optString("duration", ""))
            )
        }
    }

    suspend fun checkAppVersion(): AppVersionInfo? = requestJson("/api/app-version").map { j ->
        AppVersionInfo(
            minApkVersionCode = j.optInt("minApkVersionCode", 1),
            latestApkVersion = j.optString("latestApkVersion", "1.3.21"),
            message = j.optString("message", "New update available."),
            apkUrl = j.optString("apkUrl", "")
        )
    }.getOrNull()

    suspend fun authMe(): Result<User> = requestJson("/api/auth/me").map { j ->
        val u = j.optJSONObject("user") ?: j
        User(u.optString("id"), u.optString("name"), u.optString("email")).also { saveCachedUser(it) }
    }

    suspend fun auth(mode: String, name: String, email: String, password: String): Result<User> {
        val payload = JSONObject().apply {
            if (mode == "signup") put("name", name)
            put("email", email)
            put("password", password)
        }
        return requestJson("/api/auth/$mode", "POST", payload).map { j ->
            val token = j.optString("token")
            if (token.isNotBlank()) saveToken(token)
            val u = j.optJSONObject("user") ?: JSONObject()
            User(u.optString("id"), u.optString("name", name), u.optString("email", email)).also {
                saveCachedUser(it)
            }
        }
    }

    suspend fun updateAccount(name: String?, currentPassword: String?, newPassword: String?): Result<User> {
        val payload = JSONObject().apply {
            if (!name.isNullOrBlank()) put("name", name)
            if (!currentPassword.isNullOrBlank()) put("currentPassword", currentPassword)
            if (!newPassword.isNullOrBlank()) put("newPassword", newPassword)
        }
        return requestJson("/api/auth/update", "PUT", payload).map { j ->
            val u = j.optJSONObject("user") ?: JSONObject()
            User(u.optString("id"), u.optString("name"), u.optString("email")).also { saveCachedUser(it) }
        }
    }

    suspend fun deleteAccount(): Result<Unit> = requestJson("/api/auth/delete", "DELETE").map {
        saveToken(null)
        saveCachedUser(null)
    }

    suspend fun fetchHomePlaylists(fresh: Boolean = false): Result<Map<String, List<Track>>> =
        requestJson("/api/playlists/all${if (fresh) "?fresh=1" else ""}").map { j ->
            val map = linkedMapOf<String, List<Track>>()
            val playlists = j.optJSONObject("playlists") ?: j
            playlists.keys().forEach { k ->
                map[k] = parseTracks(playlists.optJSONArray(k))
            }
            if (map.isNotEmpty()) saveCachedHomeSections(map)
            map
        }

    suspend fun fetchPlaylist(type: String): Result<List<Track>> =
        requestJson("/api/playlists/${enc(type)}").map { j ->
            parseTracks(j.optJSONArray("results").takeIf { it != null } ?: j.optJSONArray("tracks"))
        }

    suspend fun fetchRecommendations(): Result<List<Track>> =
        requestJson("/api/recommendations").map { j ->
            parseTracks(j.optJSONArray("results")).also { list ->
                if (list.isNotEmpty()) saveCachedRecommendations(list)
            }
        }

    suspend fun search(query: String, fresh: Boolean = false): Result<List<Track>> =
        requestJson("/api/search?q=${enc(query)}${if (fresh) "&fresh=1" else ""}").map { j ->
            parseTracks(j.optJSONArray("results"))
        }

    fun getCachedSuggestions(query: String): List<String>? {
        val key = query.trim().lowercase()
        if (key.length < 2) return null
        return synchronized(suggestCache) {
            val cached = suggestCache[key]
            if (cached != null && cached.first > System.currentTimeMillis()) cached.second else null
        }
    }

    suspend fun searchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        val key = clean.lowercase()
        if (key.length < 2) return@withContext emptyList()

        getCachedSuggestions(clean)?.let { return@withContext it }

        // Fast direct YouTube autocomplete (~50ms, zero Render server load, works for guests too)
        val ytList = runCatching {
            val fastClient = httpClient.newBuilder()
                .callTimeout(1800, TimeUnit.MILLISECONDS)
                .build()
            val req = Request.Builder()
                .url("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=${enc(clean)}")
                .header("User-Agent", "Mozilla/5.0")
                .get()
                .build()
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty()
                val root = JSONArray(raw)
                val arr = root.optJSONArray(1) ?: return@use emptyList()
                (0 until arr.length())
                    .mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                    .distinct()
                    .take(8)
            }
        }.getOrDefault(emptyList())

        val finalList = if (ytList.isNotEmpty()) {
            ytList
        } else if (getToken() != null) {
            requestJson("/api/search-suggestions?q=${enc(clean)}").map { j ->
                val arr = j.optJSONArray("suggestions") ?: return@map emptyList()
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.take(8)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        if (finalList.isNotEmpty()) {
            synchronized(suggestCache) {
                suggestCache[key] = (System.currentTimeMillis() + 5 * 60 * 1000L) to finalList
            }
        }
        finalList
    }

    suspend fun fetchSearchHistory(): List<String> =
        requestJson("/api/search-history").map { j ->
            val arr = j.optJSONArray("history") ?: return@map emptyList()
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.optString("query") ?: arr.optString(i).takeIf { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())

    suspend fun saveSearchHistory(query: String) {
        requestJson("/api/search-history", "POST", JSONObject().put("query", query))
    }

    suspend fun deleteSearchHistoryItem(query: String) {
        requestJson("/api/search-history/${enc(query)}", "DELETE")
    }

    suspend fun clearSearchHistory() {
        requestJson("/api/search-history", "DELETE")
    }

    suspend fun fetchRelated(videoId: String, title: String = "", channel: String = ""): List<Track> =
        requestJson("/api/related?videoId=${enc(videoId)}&title=${enc(title)}&channel=${enc(channel)}")
            .map { j -> parseTracks(j.optJSONArray("results")) }
            .getOrDefault(emptyList())

    suspend fun fetchLikedIds(): Set<String> =
        requestJson("/api/liked").map { j ->
            val obj = j.optJSONObject("liked")
            if (obj != null) {
                val out = mutableSetOf<String>()
                obj.keys().forEach { k -> if (k.isNotBlank() && obj.optBoolean(k, true)) out.add(k) }
                return@map out
            }
            val arr = j.optJSONArray("liked") ?: return@map emptySet()
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        }.getOrDefault(emptySet())

    suspend fun fetchLikedSongs(): List<Track> =
        requestJson("/api/liked/songs").map { j -> parseTracks(j.optJSONArray("songs")) }.getOrDefault(emptyList())

    suspend fun toggleLike(track: Track): Result<Boolean> {
        val body = JSONObject().apply {
            put("videoId", track.videoId)
            put("title", track.title)
            put("channel", track.channel)
            put("thumbnail", track.thumbnail)
            put("duration", track.duration)
        }
        return requestJson("/api/liked/toggle", "POST", body).map { j -> j.optBoolean("liked", false) }
    }

    suspend fun fetchUserPlaylists(): List<UserPlaylist> =
        requestJson("/api/user-playlists").map { j ->
            val arr = j.optJSONArray("playlists") ?: return@map emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                UserPlaylist(
                    id = o.optString("id"),
                    name = o.optString("name", "Playlist"),
                    songCount = o.optInt("song_count", o.optInt("songCount", 0)),
                    cover = o.optString("cover", "")
                )
            }
        }.getOrDefault(emptyList())

    suspend fun createUserPlaylist(name: String): Result<UserPlaylist> =
        requestJson("/api/user-playlists", "POST", JSONObject().put("name", name)).map { j ->
            val o = j.optJSONObject("playlist") ?: j
            UserPlaylist(o.optString("id"), o.optString("name", name), 0, "")
        }

    suspend fun deleteUserPlaylist(id: String) {
        requestJson("/api/user-playlists/$id", "DELETE")
    }

    suspend fun fetchUserPlaylistSongs(id: String): Pair<String, List<Track>> =
        requestJson("/api/user-playlists/$id/songs").map { j ->
            val name = j.optJSONObject("playlist")?.optString("name") ?: j.optString("name", "Playlist")
            val rawSongs = parseTracks(j.optJSONArray("songs"))
            name to applyPlaylistOrder(id, rawSongs)
        }.getOrDefault("Playlist" to emptyList())

    fun savePlaylistOrder(playlistId: String, videoIds: List<String>) {
        val arr = JSONArray()
        videoIds.forEach { arr.put(it) }
        prefs.edit().putString("rx_pl_order_$playlistId", arr.toString()).apply()
    }

    private fun applyPlaylistOrder(playlistId: String, songs: List<Track>): List<Track> {
        val raw = prefs.getString("rx_pl_order_$playlistId", null) ?: return songs
        val order = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrNull() ?: return songs
        if (order.isEmpty()) return songs
        val byId = songs.associateBy { it.videoId }.toMutableMap()
        val ordered = mutableListOf<Track>()
        for (vid in order) {
            byId.remove(vid)?.let { ordered.add(it) }
        }
        ordered.addAll(byId.values)
        return ordered
    }

    suspend fun addSongToPlaylist(playlistId: String, track: Track): Result<Unit> {
        val body = JSONObject().apply {
            put("videoId", track.videoId)
            put("title", track.title)
            put("channel", track.channel)
            put("thumbnail", track.thumbnail)
            put("duration", track.duration)
        }
        return requestJson("/api/user-playlists/$playlistId/songs", "POST", body).map { }
    }

    suspend fun removeSongFromPlaylist(playlistId: String, videoId: String) {
        requestJson("/api/user-playlists/$playlistId/songs/${enc(videoId)}", "DELETE")
    }

    private fun parseDurationSec(raw: String): Int {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0
        clean.toIntOrNull()?.let { return it }
        val parts = clean.split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    suspend fun fetchLyrics(videoId: String, title: String, channel: String, duration: String = ""): List<LyricLine> {
        val durSec = parseDurationSec(duration)
        val durParam = if (durSec > 0) "&duration=$durSec" else ""
        return requestJson("/api/lyrics?videoId=${enc(videoId)}&title=${enc(title)}&channel=${enc(channel)}$durParam").map { j ->
            val arr = j.optJSONArray("synced") ?: j.optJSONArray("lines")
            if (arr != null && arr.length() > 0) {
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    LyricLine(o.optDouble("time", 0.0), o.optString("text", ""))
                }
            } else {
                val plain = j.optString("plain", "").trim()
                if (plain.isNotEmpty()) {
                    plain.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { LyricLine(-1.0, it) }
                } else {
                    emptyList()
                }
            }
        }.getOrDefault(emptyList())
    }

    fun streamFallbackUrl(videoId: String): String =
        "$baseUrl/api/stream?url=${enc("https://www.youtube.com/watch?v=$videoId")}"
}
