package com.relaxify.app.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object NewPipeAudioExtractor {
    private const val CACHE_TTL_MS = 20 * 60 * 1000L
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private data class CachedStream(
        val url: String,
        val mimeType: String,
        val expiresAt: Long
    )

    private val cache = ConcurrentHashMap<String, CachedStream>()
    @Volatile
    private var initialized = false

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Synchronized
    private fun ensureInit() {
        if (initialized) return
        NewPipe.init(object : Downloader() {
            override fun execute(request: NpRequest): NpResponse {
                val b = Request.Builder()
                    .url(request.url())
                    .header("User-Agent", USER_AGENT)
                request.headers().forEach { (k, vals) ->
                    vals.forEach { v -> b.addHeader(k, v) }
                }
                val data = request.dataToSend()
                when {
                    data != null -> b.method(
                        request.httpMethod(),
                        data.toRequestBody("application/json".toMediaType())
                    )
                    request.httpMethod().equals("POST", ignoreCase = true) ->
                        b.post(ByteArray(0).toRequestBody(null))
                    else -> b.method(request.httpMethod(), null)
                }
                okHttp.newCall(b.build()).execute().use { res ->
                    if (res.code == 429) {
                        throw ReCaptchaException("reCaptcha Challenge requested", request.url())
                    }
                    return NpResponse(
                        res.code,
                        res.message,
                        res.headers.toMultimap(),
                        res.body?.string().orEmpty(),
                        res.request.url.toString()
                    )
                }
            }
        })
        initialized = true
    }

    fun invalidate(videoId: String) {
        cache.remove(videoId)
    }

    private fun resolveViaInnerTube(
        videoId: String,
        clientName: String,
        clientVersion: String,
        clientUserAgent: String
    ): String? = runCatching {
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyOk", true)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", clientName)
                    put("clientVersion", clientVersion)
                    put("hl", "en")
                    put("gl", "IN")
                })
            })
        }
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("Content-Type", "application/json")
            .header("User-Agent", clientUserAgent)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        okHttp.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@runCatching null
            val json = JSONObject(res.body?.string().orEmpty())
            val status = json.optJSONObject("playabilityStatus")?.optString("status")
            if (status != "OK") return@runCatching null

            val streamingData = json.optJSONObject("streamingData") ?: return@runCatching null
            val adaptive = streamingData.optJSONArray("adaptiveFormats")
            val candidates = mutableListOf<Pair<Int, String>>()
            if (adaptive != null) {
                for (i in 0 until adaptive.length()) {
                    val f = adaptive.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType", "")
                    val url = f.optString("url", "")
                    if (url.isBlank() || !mime.startsWith("audio/")) continue
                    val bitrate = f.optInt("bitrate", 0)
                    val score = bitrate + if (mime.contains("mp4", true)) 50_000 else 0
                    candidates.add(score to url)
                }
            }
            candidates.maxByOrNull { it.first }?.second
        }
    }.getOrNull()

    private fun resolveViaNewPipe(videoId: String): String? = runCatching {
        ensureInit()
        val ytUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, ytUrl)

        val audioStreams: List<AudioStream> = info.audioStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && !it.content.isNullOrBlank() }

        val chosen = audioStreams
            .filter { it.format?.mimeType?.contains("mp4", true) == true || it.format?.mimeType?.contains("m4a", true) == true }
            .maxByOrNull { it.averageBitrate }
            ?: audioStreams.maxByOrNull { it.averageBitrate }
            ?: info.videoStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && !it.content.isNullOrBlank() }
                .minByOrNull { it.resolution?.replace("p", "")?.toIntOrNull() ?: 9999 }

        chosen?.content?.takeIf { it.isNotBlank() }
    }.getOrNull()

    suspend fun resolveAudioUrl(
        videoId: String,
        forceRefresh: Boolean = false,
        preferAlternate: Boolean = false
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                if (!forceRefresh && !preferAlternate) {
                    cache[videoId]?.let { c ->
                        if (c.expiresAt > now) return@runCatching c.url
                    }
                }

                val resolved = if (preferAlternate) {
                    resolveViaNewPipe(videoId)
                        ?: resolveViaInnerTube(
                            videoId,
                            clientName = "IOS",
                            clientVersion = "19.45.4",
                            clientUserAgent = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X)"
                        )
                        ?: resolveViaInnerTube(
                            videoId,
                            clientName = "ANDROID_VR",
                            clientVersion = "1.56.21",
                            clientUserAgent = "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1)"
                        )
                } else {
                    resolveViaInnerTube(
                        videoId,
                        clientName = "ANDROID_VR",
                        clientVersion = "1.56.21",
                        clientUserAgent = "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1)"
                    )
                        ?: resolveViaNewPipe(videoId)
                        ?: resolveViaInnerTube(
                            videoId,
                            clientName = "IOS",
                            clientVersion = "19.45.4",
                            clientUserAgent = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X)"
                        )
                } ?: throw IllegalStateException("No playable stream found across clients")

                cache[videoId] = CachedStream(
                    url = resolved,
                    mimeType = "audio/mp4",
                    expiresAt = now + CACHE_TTL_MS
                )
                resolved
            }
        }
}
