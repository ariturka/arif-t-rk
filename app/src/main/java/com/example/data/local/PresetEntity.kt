package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.QuadPreset

@Entity(tableName = "quad_presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val slot1ChannelId: Long,
    val slot2ChannelId: Long,
    val slot3ChannelId: Long,
    val slot4ChannelId: Long
) {
    fun toDomain(): QuadPreset = QuadPreset(
        id = id,
        name = name,
        slot1ChannelId = slot1ChannelId,
        slot2ChannelId = slot2ChannelId,
        slot3ChannelId = slot3ChannelId,
        slot4ChannelId = slot4ChannelId
    )
}
