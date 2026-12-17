package com.example.data.model

enum class LayoutMode(val labelTr: String, val shortLabel: String) {
    QUAD_2X2("2x2 Dörtlü", "2x2")
}

enum class VideoQualityCap(
    val labelTr: String,
    val descriptionTr: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxBitrateBps: Int,
    val youtubeQualityHint: String
) {
    ULTRA_LOW_240P(
        labelTr = "240p • En Hafif",
        descriptionTr = "En düşük veri ve işlemci yükü",
        maxWidth = 426,
        maxHeight = 240,
        maxBitrateBps = 450_000,
        youtubeQualityHint = "small"
    ),
    LOW_360P(
        labelTr = "360p • Önerilen",
        descriptionTr = "4 ekran aynı anda akıcı oynatma",
        maxWidth = 640,
        maxHeight = 360,
        maxBitrateBps = 850_000,
        youtubeQualityHint = "medium"
    ),
    MEDIUM_480P(
        labelTr = "480p • Daha Net",
        descriptionTr = "Daha net görüntü, orta düzey yük",
        maxWidth = 854,
        maxHeight = 480,
        maxBitrateBps = 1_500_000,
        youtubeQualityHint = "large"
    )
}

enum class ResizePreference(val labelTr: String) {
    FILL("Tam Kapla"),
    ZOOM("Yakınlaştır"),
    FIT("Oranlı")
}

enum class SlotPlaybackStatus {
    IDLE,
    BUFFERING,
    PLAYING,
    ERROR
}

enum class PlaybackEngineMode {
    EXO_HLS,
    YOUTUBE_EMBED
}

data class SlotTelemetry(
    val slotIndex: Int,
    val status: SlotPlaybackStatus = SlotPlaybackStatus.IDLE,
    val engineMode: PlaybackEngineMode = PlaybackEngineMode.EXO_HLS,
    val videoId: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val errorMessage: String? = null
) {
    val resolutionBadge: String?
        get() = when {
            videoHeight > 0 -> "${videoHeight}p"
            engineMode == PlaybackEngineMode.YOUTUBE_EMBED && status == SlotPlaybackStatus.PLAYING -> "YT"
            else -> null
        }
}

data class TvChannel(
    val id: Long = 0,
    val name: String,
    val streamUrl: String,
    val fallbackHlsUrl: String? = null,
    val category: String = "Genel",
    val logoUrl: String? = null,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false
)

data class QuadPreset(
    val id: Long = 0,
    val name: String,
    val slot1ChannelId: Long,
    val slot2ChannelId: Long,
    val slot3ChannelId: Long,
    val slot4ChannelId: Long
)

object DefaultCatalog {
    const val IPTV_ORG_TR_URL = "https://iptv-org.github.io/iptv/countries/tr.m3u"

    val defaultChannels: List<TvChannel> = listOf(
        TvChannel(
            id = 1,
            name = "TRT Haber",
            streamUrl = "https://www.youtube.com/@trthaber/live",
            fallbackHlsUrl = "https://tv-trthaber.medya.trt.com.tr/master.m3u8",
            category = "Haber",
            isFavorite = true
        ),
        TvChannel(
            id = 2,
            name = "HaberTürk TV",
            streamUrl = "https://www.youtube.com/@HaberturkTV/live",
            fallbackHlsUrl = "https://tv.ensonhaber.com/haberturk/haberturk.m3u8",
            category = "Haber",
            isFavorite = true
        ),
        TvChannel(
            id = 3,
            name = "NTV",
            streamUrl = "https://www.youtube.com/@NTV/live",
            fallbackHlsUrl = "https://dogus.daioncdn.net/ntv/ntv.m3u8?app=ntv_web",
            category = "Haber",
            isFavorite = true
        ),
        TvChannel(
            id = 4,
            name = "Halk TV",
            streamUrl = "https://www.youtube.com/@Halktvkanali/live",
            fallbackHlsUrl = "https://halktv-live.daioncdn.net/halktv/halktv.m3u8",
            category = "Haber",
            isFavorite = true
        ),
        TvChannel(
            id = 5,
            name = "Haber Global",
            streamUrl = "https://www.youtube.com/@haberglobal/live",
            fallbackHlsUrl = "https://tv.ensonhaber.com/haberglobal/haberglobal.m3u8",
            category = "Haber",
            isFavorite = true
        ),
        TvChannel(
            id = 6,
            name = "Bloomberg HT",
            streamUrl = "https://www.youtube.com/@BloombergHT/live",
            fallbackHlsUrl = "https://ciner.daioncdn.net/bloomberght/bloomberght.m3u8?app=web",
            category = "Ekonomi",
            isFavorite = true
        ),
        TvChannel(
            id = 7,
            name = "TRT 1",
            streamUrl = "https://www.youtube.com/@trt1/live",
            fallbackHlsUrl = "https://tv-trt1.medya.trt.com.tr/master.m3u8",
            category = "Genel",
            isFavorite = true
        ),
        TvChannel(
            id = 8,
            name = "HT Spor",
            streamUrl = "https://www.youtube.com/@HTSpor/live",
            fallbackHlsUrl = "https://ciner.daioncdn.net/ht-spor/ht-spor.m3u8?app=web",
            category = "Spor",
            isFavorite = true
        ),
        TvChannel(
            id = 9,
            name = "TGRT Haber",
            streamUrl = "https://www.youtube.com/@tgrthaber/live",
            fallbackHlsUrl = "https://canli.tgrthaber.com/tgrt.m3u8",
            category = "Haber"
        ),
        TvChannel(
            id = 10,
            name = "CNN Türk",
            streamUrl = "https://www.youtube.com/@cnnturk/live",
            fallbackHlsUrl = "http://85.117.61.84/cnnturk/index.m3u8",
            category = "Haber"
        ),
        TvChannel(
            id = 11,
            name = "Tele 1",
            streamUrl = "https://www.youtube.com/@tele1comtr/live",
            fallbackHlsUrl = "https://tele1-live.ercdn.net/tele1/tele1.m3u8",
            category = "Haber"
        ),
        TvChannel(
            id = 12,
            name = "TRT Spor",
            streamUrl = "https://www.youtube.com/@trtspor/live",
            fallbackHlsUrl = "https://tv-trtspor1.medya.trt.com.tr/master.m3u8",
            category = "Spor"
        ),
        TvChannel(
            id = 13,
            name = "TRT Belgesel",
            streamUrl = "https://www.youtube.com/@TRTBelgesel/live",
            fallbackHlsUrl = "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8",
            category = "Belgesel"
        ),
        TvChannel(
            id = 14,
            name = "Al Jazeera English",
            streamUrl = "https://www.youtube.com/@aljazeeraenglish/live",
            fallbackHlsUrl = "https://live-hls-web-aje.getaj.net/AJE/index.m3u8",
            category = "Dünya"
        ),
        TvChannel(
            id = 15,
            name = "DW English",
            streamUrl = "https://www.youtube.com/@dwnews/live",
            fallbackHlsUrl = "https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/index.m3u8",
            category = "Dünya"
        ),
        TvChannel(
            id = 16,
            name = "France 24 English",
            streamUrl = "https://www.youtube.com/@FRANCE24English/live",
            fallbackHlsUrl = "https://live.france24.com/hls/live/2037218/F24_EN_HI_HLS/master.m3u8",
            category = "Dünya"
        )
    )
}
