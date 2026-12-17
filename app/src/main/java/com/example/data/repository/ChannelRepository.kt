package com.example.data.repository

import com.example.data.local.PresetEntity
import com.example.data.local.TvDao
import com.example.data.local.toEntity
import com.example.data.model.DefaultCatalog
import com.example.data.model.QuadPreset
import com.example.data.model.TvChannel
import com.example.data.playlist.M3uParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChannelRepository(
    private val tvDao: TvDao,
    private val m3uParser: M3uParser = M3uParser()
) {
    val channelsFlow: Flow<List<TvChannel>> = tvDao.observeAllChannels().map { list ->
        list.map { it.toDomain() }
    }

    val presetsFlow: Flow<List<QuadPreset>> = tvDao.observePresets().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureSeeded() {
        if (tvDao.getChannelCount() == 0) {
            val entities = DefaultCatalog.defaultChannels.mapIndexed { idx, ch ->
                ch.toEntity(sortOrder = idx)
            }
            tvDao.insertChannelsIgnore(entities)

            tvDao.insertPreset(
                PresetEntity(
                    name = "Haber Duvarı (TRT Haber • HaberTürk • NTV • Halk TV)",
                    slot1ChannelId = 1L,
                    slot2ChannelId = 2L,
                    slot3ChannelId = 3L,
                    slot4ChannelId = 4L
                )
            )
            tvDao.insertPreset(
                PresetEntity(
                    name = "Genel, Ekonomi & Spor (TRT 1 • Bloomberg • Haber Global • HT Spor)",
                    slot1ChannelId = 7L,
                    slot2ChannelId = 6L,
                    slot3ChannelId = 5L,
                    slot4ChannelId = 8L
                )
            )
            tvDao.insertPreset(
                PresetEntity(
                    name = "Dünya Haberleri (Al Jazeera • DW • France 24 • TRT Haber)",
                    slot1ChannelId = 14L,
                    slot2ChannelId = 15L,
                    slot3ChannelId = 16L,
                    slot4ChannelId = 1L
                )
            )
        } else {
            tvDao.syncDefaultChannelsIfChanged(DefaultCatalog.defaultChannels)
        }
    }

    suspend fun importM3uFromUrl(url: String): Result<Int> {
        val result = m3uParser.fetchAndParse(url)
        return result.map { parsedChannels ->
            val entities = parsedChannels.mapIndexed { idx, ch ->
                ch.toEntity(sortOrder = 100 + idx)
            }
            val insertedIds = tvDao.insertChannelsIgnore(entities)
            insertedIds.count { it > 0 }
        }
    }

    suspend fun addCustomChannel(name: String, url: String, category: String): Result<Long> {
        return runCatching {
            val trimmed = url.trim()
            val normalizedUrl = when {
                Regex("^[a-zA-Z0-9_-]{11}$").matches(trimmed) ->
                    "https://www.youtube.com/watch?v=$trimmed"
                trimmed.startsWith("@") ->
                    "https://www.youtube.com/$trimmed/live"
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("rtsp://", ignoreCase = true) -> trimmed
                else -> error("Geçerli bir YouTube linki (@kanal/live, watch?v=...), Video ID veya HLS/M3U8 adresi girin.")
            }
            val cleanName = name.trim().ifBlank {
                if (normalizedUrl.contains("youtube.com", ignoreCase = true)) {
                    "YouTube Canlı"
                } else {
                    "Özel Kanal"
                }
            }
            val entity = TvChannel(
                name = cleanName,
                streamUrl = normalizedUrl,
                category = category.ifBlank { "Özel" },
                isFavorite = true,
                isCustom = true
            ).toEntity(sortOrder = 50)
            tvDao.upsertChannel(entity)
        }
    }

    suspend fun toggleFavorite(channel: TvChannel) {
        tvDao.updateFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun deleteChannel(channelId: Long) {
        tvDao.deleteChannelById(channelId)
    }

    suspend fun savePreset(name: String, slotChannelIds: List<Long>) {
        if (slotChannelIds.size != 4) return
        tvDao.insertPreset(
            PresetEntity(
                name = name.trim().ifBlank { "Kayıtlı Dörtlü" },
                slot1ChannelId = slotChannelIds[0],
                slot2ChannelId = slotChannelIds[1],
                slot3ChannelId = slotChannelIds[2],
                slot4ChannelId = slotChannelIds[3]
            )
        )
    }

    suspend fun deletePreset(presetId: Long) {
        tvDao.deletePresetById(presetId)
    }
}
