package com.example.data.playlist

import com.example.data.model.TvChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class M3uParser {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchAndParse(m3uUrl: String): Result<List<TvChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = m3uUrl.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Geçerli bir http:// veya https:// M3U adresi girin."
            }

            val request = Request.Builder()
                .url(trimmed)
                .header("User-Agent", "QuadTV/1.0 (GoogleTV; Android)")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Liste indirilemedi (HTTP ${response.code})")
                }
                val bodyText = response.body?.string().orEmpty()
                if (bodyText.isBlank()) {
                    error("M3U dosyası boş görünüyor.")
                }
                val parsed = parseContent(bodyText)
                if (parsed.isEmpty()) {
                    error("Liste içinde geçerli canlı yayın bağlantısı bulunamadı.")
                }
                parsed
            }
        }
    }

    fun parseContent(rawM3u: String): List<TvChannel> {
        val lines = rawM3u.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val channels = mutableListOf<TvChannel>()

        var pendingName: String? = null
        var pendingLogo: String? = null
        var pendingGroup: String = "M3U Liste"

        for (line in lines) {
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    pendingLogo = extractAttr(line, "tvg-logo")?.takeIf { it.isNotBlank() }
                    pendingGroup = extractAttr(line, "group-title")
                        ?.takeIf { it.isNotBlank() }
                        ?.substringBefore(";")
                        ?.trim()
                        ?: "M3U Liste"

                    val commaIndex = line.lastIndexOf(',')
                    val rawTitle = if (commaIndex in 0 until line.lastIndex) {
                        line.substring(commaIndex + 1).trim()
                    } else {
                        extractAttr(line, "tvg-name") ?: "Canlı Kanal"
                    }
                    pendingName = rawTitle.ifBlank { "Canlı Kanal" }
                }

                line.startsWith("#") -> {
                    // Skip other metadata directives such as #EXTM3U, #EXTVLCOPT, #KODIPROP
                }

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) ||
                    line.startsWith("rtsp://", ignoreCase = true) -> {
                    val channelName = pendingName ?: deriveNameFromUrl(line)
                    channels.add(
                        TvChannel(
                            name = channelName,
                            streamUrl = line,
                            category = normalizeCategory(pendingGroup),
                            logoUrl = pendingLogo,
                            isFavorite = false,
                            isCustom = true
                        )
                    )
                    pendingName = null
                    pendingLogo = null
                    pendingGroup = "M3U Liste"
                }
            }
        }

        return channels.distinctBy { it.streamUrl }
    }

    private fun extractAttr(line: String, attr: String): String? {
        val regex = Regex("""$attr="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun deriveNameFromUrl(url: String): String {
        return url.substringAfterLast('/').substringBefore('?').ifBlank { "Canlı Akış" }
    }

    private fun normalizeCategory(raw: String): String {
        val lower = raw.lowercase()
        return when {
            "news" in lower || "haber" in lower -> "Haber"
            "sport" in lower || "spor" in lower -> "Spor"
            "doc" in lower || "belgesel" in lower -> "Belgesel"
            "music" in lower || "müzik" in lower || "muzik" in lower -> "Müzik"
            "kid" in lower || "çocuk" in lower || "cocuk" in lower -> "Çocuk"
            "general" in lower || "genel" in lower || "ulusal" in lower -> "Genel"
            else -> raw.take(24)
        }
    }
}
