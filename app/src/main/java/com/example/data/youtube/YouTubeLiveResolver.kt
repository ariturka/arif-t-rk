package com.example.data.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface ResolvedStream {
    data class DirectHls(
        val hlsUrl: String,
        val videoId: String? = null
    ) : ResolvedStream

    data class EmbedAvailable(
        val videoId: String,
        val reason: String
    ) : ResolvedStream
}

class YouTubeLiveResolver {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private data class PageMetadata(
        val videoId: String?,
        val hlsManifestUrl: String?,
        val visitorData: String?,
        val isOffline: Boolean
    )

    private data class CachedEntry(
        val resolved: ResolvedStream,
        val timestampMs: Long
    )

    private val cache = ConcurrentHashMap<String, CachedEntry>()

    suspend fun resolve(sourceUrl: String, forceRefresh: Boolean = false): Result<ResolvedStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = sourceUrl.trim()
                if (!isYouTubeInput(trimmed)) {
                    return@runCatching ResolvedStream.DirectHls(hlsUrl = trimmed)
                }

                if (!forceRefresh) {
                    cache[trimmed]?.let { cached ->
                        if (System.currentTimeMillis() - cached.timestampMs < CACHE_TTL_MS) {
                            return@runCatching cached.resolved
                        }
                    }
                }

                val directVideoId = extractDirectVideoId(trimmed)
                val targetPageUrl = if (directVideoId != null) {
                    "https://www.youtube.com/watch?v=$directVideoId"
                } else if (trimmed.endsWith("/live", ignoreCase = true)) {
                    trimmed
                } else {
                    "${trimmed.trimEnd('/')}/live"
                }

                val pageMeta = fetchPageMetadata(targetPageUrl)
                val videoId = directVideoId ?: pageMeta.videoId
                    ?: error("YouTube canlı yayın kimliği bulunamadı")

                val resolved = when {
                    !pageMeta.hlsManifestUrl.isNullOrBlank() -> {
                        ResolvedStream.DirectHls(
                            hlsUrl = pageMeta.hlsManifestUrl,
                            videoId = videoId
                        )
                    }
                    pageMeta.isOffline -> {
                        ResolvedStream.EmbedAvailable(
                            videoId = videoId,
                            reason = "Kanal şu an canlı yayında değil"
                        )
                    }
                    else -> {
                        val apiHls = fetchHlsManifestUrl(videoId, pageMeta.visitorData)
                        if (!apiHls.isNullOrBlank()) {
                            ResolvedStream.DirectHls(hlsUrl = apiHls, videoId = videoId)
                        } else {
                            ResolvedStream.EmbedAvailable(
                                videoId = videoId,
                                reason = "Doğrudan HLS akışı alınamadı"
                            )
                        }
                    }
                }

                cache[trimmed] = CachedEntry(resolved, System.currentTimeMillis())
                resolved
            }
        }

    fun isYouTubeInput(url: String): Boolean {
        return url.contains("youtube.com", ignoreCase = true) ||
            url.contains("youtu.be", ignoreCase = true) ||
            VIDEO_ID_ONLY_REGEX.matches(url.trim())
    }

    private fun extractDirectVideoId(input: String): String? {
        if (VIDEO_ID_ONLY_REGEX.matches(input)) return input

        Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(input)?.groupValues?.getOrNull(1)?.let {
            return it
        }
        Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(input)?.groupValues?.getOrNull(1)?.let {
            return it
        }
        Regex("youtube\\.com/(?:live|embed)/([a-zA-Z0-9_-]{11})").find(input)?.groupValues?.getOrNull(1)?.let {
            return it
        }
        return null
    }

    private fun fetchPageMetadata(url: String): PageMetadata {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
                .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("Cookie", "CONSENT=YES+cb.20210328-17-p0.tr+FX+999; SOCS=CAI")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use PageMetadata(null, null, null, false)
                }
                val finalUrl = response.request.url.toString()
                val html = response.body?.string().orEmpty()
                if (html.isBlank()) {
                    return@use PageMetadata(extractDirectVideoId(finalUrl), null, null, false)
                }

                val vid = extractDirectVideoId(finalUrl)
                    ?: CANONICAL_REGEX.find(html)?.groupValues?.getOrNull(1)
                    ?: VIDEO_DETAILS_ID_REGEX.find(html)?.groupValues?.getOrNull(1)
                    ?: JSON_VIDEO_ID_REGEX.find(html)?.groupValues?.getOrNull(1)

                val rawHls = HLS_MANIFEST_REGEX.find(html)?.groupValues?.getOrNull(1)
                val hlsUrl = rawHls?.let { unescapeJsonString(it) }?.takeIf { it.startsWith("http") }

                val visitorData = VISITOR_DATA_REGEX.find(html)?.groupValues?.getOrNull(1)
                val isOffline = html.contains("\"status\":\"LIVE_STREAM_OFFLINE\"")

                PageMetadata(
                    videoId = vid,
                    hlsManifestUrl = hlsUrl,
                    visitorData = visitorData,
                    isOffline = isOffline
                )
            }
        }.getOrElse { PageMetadata(null, null, null, false) }
    }

    private suspend fun fetchHlsManifestUrl(videoId: String, visitorData: String?): String? =
        coroutineScope {
            val clients = listOf(
                ClientProfile(
                    name = "ANDROID_VR",
                    clientIdHeader = "28",
                    version = "1.60.19",
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
                ),
                ClientProfile(
                    name = "IOS",
                    clientIdHeader = "5",
                    version = "20.10.4",
                    userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
                )
            )

            val deferreds = clients.map { profile ->
                async(Dispatchers.IO) {
                    requestPlayerHls(videoId, profile, visitorData)
                }
            }
            deferreds.firstNotNullOfOrNull { it.await() }
        }

    private fun requestPlayerHls(
        videoId: String,
        profile: ClientProfile,
        visitorData: String?
    ): String? {
        return runCatching {
            val clientObj = JSONObject().apply {
                put("clientName", profile.name)
                put("clientVersion", profile.version)
                put("hl", "tr")
                put("gl", "TR")
                if (!visitorData.isNullOrBlank()) {
                    put("visitorData", visitorData)
                }
            }
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                put(
                    "context",
                    JSONObject().apply {
                        put("client", clientObj)
                    }
                )
            }

            val reqBuilder = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .header("Content-Type", "application/json")
                .header("Origin", "https://www.youtube.com")
                .header("User-Agent", profile.userAgent)
                .header("X-YouTube-Client-Name", profile.clientIdHeader)
                .header("X-YouTube-Client-Version", profile.version)

            if (!visitorData.isNullOrBlank()) {
                reqBuilder.header("X-Goog-Visitor-Id", visitorData)
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null

                val json = JSONObject(body)
                val streamingData = json.optJSONObject("streamingData") ?: return null
                streamingData.optString("hlsManifestUrl").takeIf { it.startsWith("http") }
            }
        }.getOrNull()
    }

    private fun unescapeJsonString(raw: String): String {
        return raw
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\/", "/")
    }

    private data class ClientProfile(
        val name: String,
        val clientIdHeader: String,
        val version: String,
        val userAgent: String
    )

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val VIDEO_ID_ONLY_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
        private val CANONICAL_REGEX =
            Regex("""<link\s+rel="canonical"\s+href="https://www\.youtube\.com/watch\?v=([a-zA-Z0-9_-]{11})"""")
        private val VIDEO_DETAILS_ID_REGEX =
            Regex(""""videoDetails":\s*\{[^}]*"videoId":"([a-zA-Z0-9_-]{11})"""")
        private val JSON_VIDEO_ID_REGEX =
            Regex(""""videoId":"([a-zA-Z0-9_-]{11})"""")
        private val HLS_MANIFEST_REGEX =
            Regex(""""hlsManifestUrl":"([^"]+)"""")
        private val VISITOR_DATA_REGEX =
            Regex(""""visitorData":"([^"]+)"""")
    }
}
