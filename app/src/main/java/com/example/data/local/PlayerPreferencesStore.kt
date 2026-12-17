package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LayoutMode
import com.example.data.model.ResizePreference
import com.example.data.model.VideoQualityCap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playerPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "quadtv_player_prefs"
)

data class PlayerPreferences(
    val slotChannelIds: List<Long> = listOf(1L, 2L, 3L, 4L),
    val activeAudioSlot: Int = 0,
    val isAllMuted: Boolean = false,
    val layoutMode: LayoutMode = LayoutMode.QUAD_2X2,
    val focusedSlot: Int = 0,
    val qualityCap: VideoQualityCap = VideoQualityCap.LOW_360P,
    val resizePreference: ResizePreference = ResizePreference.FILL,
    val lastM3uUrl: String = ""
)

class PlayerPreferencesStore(private val context: Context) {
    private object Keys {
        val SLOT_0 = longPreferencesKey("slot_0_channel_id")
        val SLOT_1 = longPreferencesKey("slot_1_channel_id")
        val SLOT_2 = longPreferencesKey("slot_2_channel_id")
        val SLOT_3 = longPreferencesKey("slot_3_channel_id")
        val ACTIVE_AUDIO_SLOT = intPreferencesKey("active_audio_slot")
        val IS_ALL_MUTED = booleanPreferencesKey("is_all_muted")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val FOCUSED_SLOT = intPreferencesKey("focused_slot")
        val QUALITY_CAP = stringPreferencesKey("quality_cap")
        val RESIZE_PREF = stringPreferencesKey("resize_pref")
        val LAST_M3U_URL = stringPreferencesKey("last_m3u_url")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.playerPrefsDataStore.data.map { prefs ->
        val slot0 = prefs[Keys.SLOT_0] ?: 1L
        val slot1 = prefs[Keys.SLOT_1] ?: 2L
        val slot2 = prefs[Keys.SLOT_2] ?: 3L
        val slot3 = prefs[Keys.SLOT_3] ?: 4L
        val activeAudio = (prefs[Keys.ACTIVE_AUDIO_SLOT] ?: 0).coerceIn(0, 3)
        val focused = (prefs[Keys.FOCUSED_SLOT] ?: 0).coerceIn(0, 3)
        val layout = prefs[Keys.LAYOUT_MODE]?.let { name ->
            LayoutMode.entries.firstOrNull { it.name == name }
        } ?: LayoutMode.QUAD_2X2
        val quality = prefs[Keys.QUALITY_CAP]?.let { name ->
            VideoQualityCap.entries.firstOrNull { it.name == name }
        } ?: VideoQualityCap.LOW_360P
        val resize = prefs[Keys.RESIZE_PREF]?.let { name ->
            ResizePreference.entries.firstOrNull { it.name == name }
        } ?: ResizePreference.FILL

        PlayerPreferences(
            slotChannelIds = listOf(slot0, slot1, slot2, slot3),
            activeAudioSlot = activeAudio,
            isAllMuted = prefs[Keys.IS_ALL_MUTED] ?: false,
            layoutMode = layout,
            focusedSlot = focused,
            qualityCap = quality,
            resizePreference = resize,
            lastM3uUrl = prefs[Keys.LAST_M3U_URL] ?: ""
        )
    }

    suspend fun saveSlotChannels(slotIds: List<Long>) {
        if (slotIds.size != 4) return
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.SLOT_0] = slotIds[0]
            prefs[Keys.SLOT_1] = slotIds[1]
            prefs[Keys.SLOT_2] = slotIds[2]
            prefs[Keys.SLOT_3] = slotIds[3]
        }
    }

    suspend fun saveActiveAudioSlot(slotIndex: Int) {
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_AUDIO_SLOT] = slotIndex.coerceIn(0, 3)
            prefs[Keys.IS_ALL_MUTED] = false
        }
    }

    suspend fun saveAllMuted(muted: Boolean) {
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.IS_ALL_MUTED] = muted
        }
    }

    suspend fun saveLayoutMode(mode: LayoutMode, focusedSlot: Int) {
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.LAYOUT_MODE] = mode.name
            prefs[Keys.FOCUSED_SLOT] = focusedSlot.coerceIn(0, 3)
        }
    }

    suspend fun saveQualityCap(cap: VideoQualityCap) {
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.QUALITY_CAP] = cap.name
        }
    }

    suspend fun saveResizePreference(pref: ResizePreference) {
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.RESIZE_PREF] = pref.name
        }
    }

    suspend fun saveLastM3uUrl(url: String) {
        context.playerPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_M3U_URL] = url
        }
    }
}
