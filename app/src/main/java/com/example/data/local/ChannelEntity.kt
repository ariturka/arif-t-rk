package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.TvChannel

@Entity(
    tableName = "channels",
    indices = [Index(value = ["streamUrl"], unique = true)]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val streamUrl: String,
    val fallbackHlsUrl: String? = null,
    val category: String,
    val logoUrl: String?,
    val isFavorite: Boolean,
    val isCustom: Boolean,
    val sortOrder: Int = 0
) {
    fun toDomain(): TvChannel = TvChannel(
        id = id,
        name = name,
        streamUrl = streamUrl,
        fallbackHlsUrl = fallbackHlsUrl,
        category = category,
        logoUrl = logoUrl,
        isFavorite = isFavorite,
        isCustom = isCustom
    )
}

fun TvChannel.toEntity(sortOrder: Int = 0): ChannelEntity = ChannelEntity(
    id = id,
    name = name,
    streamUrl = streamUrl,
    fallbackHlsUrl = fallbackHlsUrl,
    category = category,
    logoUrl = logoUrl,
    isFavorite = isFavorite,
    isCustom = isCustom,
    sortOrder = sortOrder
)
