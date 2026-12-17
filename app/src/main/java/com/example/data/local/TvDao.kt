package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TvDao {
    @Query("SELECT * FROM channels ORDER BY isFavorite DESC, sortOrder ASC, name ASC")
    fun observeAllChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT COUNT(*) FROM channels")
    suspend fun getChannelCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChannelsIgnore(channels: List<ChannelEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannel(channel: ChannelEntity): Long

    @Query("SELECT * FROM channels WHERE isCustom = 0")
    suspend fun getDefaultChannels(): List<ChannelEntity>

    @Query("UPDATE channels SET streamUrl = :streamUrl, fallbackHlsUrl = :fallbackHlsUrl WHERE id = :channelId AND isCustom = 0")
    suspend fun updateDefaultChannelStreams(channelId: Long, streamUrl: String, fallbackHlsUrl: String?)

    @androidx.room.Transaction
    suspend fun syncDefaultChannelsIfChanged(defaults: List<com.example.data.model.TvChannel>) {
        val existingById = getDefaultChannels().associateBy { it.id }
        defaults.forEach { def ->
            val current = existingById[def.id]
            if (current != null &&
                (current.streamUrl != def.streamUrl || current.fallbackHlsUrl != def.fallbackHlsUrl)
            ) {
                updateDefaultChannelStreams(def.id, def.streamUrl, def.fallbackHlsUrl)
            }
        }
    }

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun updateFavorite(channelId: Long, isFavorite: Boolean)

    @Query("DELETE FROM channels WHERE id = :channelId")
    suspend fun deleteChannelById(channelId: Long)

    @Query("SELECT * FROM quad_presets ORDER BY id ASC")
    fun observePresets(): Flow<List<PresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: PresetEntity): Long

    @Query("DELETE FROM quad_presets WHERE id = :presetId")
    suspend fun deletePresetById(presetId: Long)
}
