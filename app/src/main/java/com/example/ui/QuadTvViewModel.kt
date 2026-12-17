package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.PlayerPreferencesStore
import com.example.data.model.DefaultCatalog
import com.example.data.model.LayoutMode
import com.example.data.model.QuadPreset
import com.example.data.model.ResizePreference
import com.example.data.model.SlotTelemetry
import com.example.data.model.TvChannel
import com.example.data.model.VideoQualityCap
import com.example.data.repository.ChannelRepository
import com.example.player.QuadPlayerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuadTvUiState(
    val channels: List<TvChannel> = emptyList(),
    val slotChannels: List<TvChannel?> = List(4) { null },
    val telemetry: List<SlotTelemetry> = List(4) { SlotTelemetry(it) },
    val presets: List<QuadPreset> = emptyList(),
    val activeAudioSlot: Int = 0,
    val isAllMuted: Boolean = false,
    val layoutMode: LayoutMode = LayoutMode.QUAD_2X2,
    val focusedSlot: Int = 0,
    val qualityCap: VideoQualityCap = VideoQualityCap.LOW_360P,
    val resizePreference: ResizePreference = ResizePreference.FILL,
    val lastM3uUrl: String = DefaultCatalog.IPTV_ORG_TR_URL,
    val channelPickerForSlot: Int? = null,
    val showM3uManager: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val isImportingM3u: Boolean = false,
    val statusBannerMessage: String? = null
)

private data class ModalUiState(
    val focusedSlot: Int = 0,
    val channelPickerForSlot: Int? = null,
    val showM3uManager: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val isImportingM3u: Boolean = false,
    val statusBannerMessage: String? = null
)

class QuadTvViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = ChannelRepository(database.tvDao())
    private val prefsStore = PlayerPreferencesStore(application)
    val playerManager = QuadPlayerManager(application)

    private val modalState = MutableStateFlow(ModalUiState())

    val uiState: StateFlow<QuadTvUiState> = combine(
        repository.channelsFlow,
        repository.presetsFlow,
        prefsStore.preferencesFlow,
        playerManager.telemetryFlow,
        modalState
    ) { channels, presets, prefs, telemetry, modal ->
        val channelMap = channels.associateBy { it.id }
        val resolvedSlots = prefs.slotChannelIds.mapIndexed { idx, id ->
            channelMap[id] ?: channels.getOrNull(idx)
        }

        QuadTvUiState(
            channels = channels,
            slotChannels = resolvedSlots,
            telemetry = telemetry,
            presets = presets,
            activeAudioSlot = prefs.activeAudioSlot,
            isAllMuted = prefs.isAllMuted,
            layoutMode = LayoutMode.QUAD_2X2,
            focusedSlot = modal.focusedSlot,
            qualityCap = prefs.qualityCap,
            resizePreference = prefs.resizePreference,
            lastM3uUrl = prefs.lastM3uUrl.ifBlank { DefaultCatalog.IPTV_ORG_TR_URL },
            channelPickerForSlot = modal.channelPickerForSlot,
            showM3uManager = modal.showM3uManager,
            showSettingsDialog = modal.showSettingsDialog,
            isImportingM3u = modal.isImportingM3u,
            statusBannerMessage = modal.statusBannerMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = QuadTvUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            combine(
                repository.channelsFlow,
                prefsStore.preferencesFlow.map { it.slotChannelIds }.distinctUntilChanged()
            ) { channels, slotIds ->
                if (channels.isEmpty()) return@combine emptyList<Pair<String?, String?>>()
                val channelMap = channels.associateBy { it.id }
                slotIds.mapIndexed { idx, id ->
                    val ch = channelMap[id] ?: channels.getOrNull(idx)
                    ch?.streamUrl to ch?.fallbackHlsUrl
                }
            }.distinctUntilChanged().collectLatest { slotSources ->
                if (slotSources.isEmpty()) return@collectLatest
                slotSources.forEachIndexed { idx, (sourceUrl, fallbackUrl) ->
                    playerManager.loadSlot(
                        slotIndex = idx,
                        sourceUrl = sourceUrl,
                        fallbackHlsUrl = fallbackUrl
                    )
                }
            }
        }
        viewModelScope.launch {
            prefsStore.preferencesFlow
                .map { it.activeAudioSlot to it.isAllMuted }
                .distinctUntilChanged()
                .collectLatest { (activeSlot, isMuted) ->
                    playerManager.applyAudioRouting(activeSlot, isMuted)
                }
        }
        viewModelScope.launch {
            prefsStore.preferencesFlow
                .map { it.qualityCap }
                .distinctUntilChanged()
                .collectLatest { cap ->
                    playerManager.applyQualityStrategy(cap, LayoutMode.QUAD_2X2, 0)
                }
        }
    }

    fun selectAudioSlot(slotIndex: Int) {
        val clamped = slotIndex.coerceIn(0, 3)
        modalState.update { it.copy(focusedSlot = clamped) }
        viewModelScope.launch {
            prefsStore.saveActiveAudioSlot(clamped)
        }
    }

    fun updateFocusedSlot(slotIndex: Int) {
        val clamped = slotIndex.coerceIn(0, 3)
        modalState.update { it.copy(focusedSlot = clamped) }
    }

    fun toggleMuteAll() {
        val current = uiState.value.isAllMuted
        viewModelScope.launch {
            prefsStore.saveAllMuted(!current)
        }
    }

    fun assignChannelToSlot(slotIndex: Int, channel: TvChannel) {
        val clamped = slotIndex.coerceIn(0, 3)
        viewModelScope.launch {
            val currentIds = uiState.value.slotChannels.mapIndexed { idx, ch ->
                if (idx == clamped) channel.id else (ch?.id ?: (idx + 1L))
            }
            prefsStore.saveSlotChannels(currentIds)
            prefsStore.saveActiveAudioSlot(clamped)
            modalState.update { it.copy(channelPickerForSlot = null) }
        }
    }

    fun cycleChannelForSlot(slotIndex: Int, delta: Int) {
        val clamped = slotIndex.coerceIn(0, 3)
        val channels = uiState.value.channels
        if (channels.isEmpty()) return
        val currentId = uiState.value.slotChannels.getOrNull(clamped)?.id
        val currentIdx = channels.indexOfFirst { it.id == currentId }
        val nextIdx = if (currentIdx == -1) {
            0
        } else {
            ((currentIdx + delta) % channels.size + channels.size) % channels.size
        }
        val nextChannel = channels[nextIdx]
        viewModelScope.launch {
            val currentIds = uiState.value.slotChannels.mapIndexed { idx, ch ->
                if (idx == clamped) nextChannel.id else (ch?.id ?: (idx + 1L))
            }
            prefsStore.saveSlotChannels(currentIds)
            modalState.update {
                it.copy(statusBannerMessage = "Ekran ${clamped + 1}: ${nextChannel.name}")
            }
        }
    }

    fun swapSlots(slotA: Int, slotB: Int) {
        if (slotA !in 0..3 || slotB !in 0..3 || slotA == slotB) return
        viewModelScope.launch {
            val ids = uiState.value.slotChannels.mapIndexed { idx, ch -> ch?.id ?: (idx + 1L) }.toMutableList()
            val temp = ids[slotA]
            ids[slotA] = ids[slotB]
            ids[slotB] = temp
            prefsStore.saveSlotChannels(ids)
        }
    }

    fun applyPreset(preset: QuadPreset) {
        viewModelScope.launch {
            prefsStore.saveSlotChannels(
                listOf(
                    preset.slot1ChannelId,
                    preset.slot2ChannelId,
                    preset.slot3ChannelId,
                    preset.slot4ChannelId
                )
            )
            modalState.update {
                it.copy(
                    channelPickerForSlot = null,
                    statusBannerMessage = "\"${preset.name}\" yüklendi"
                )
            }
        }
    }

    fun saveCurrentAsPreset(name: String) {
        viewModelScope.launch {
            val ids = uiState.value.slotChannels.mapIndexed { idx, ch -> ch?.id ?: (idx + 1L) }
            repository.savePreset(name, ids)
            modalState.update { it.copy(statusBannerMessage = "Dörtlü düzen kaydedildi") }
        }
    }

    fun deletePreset(presetId: Long) {
        viewModelScope.launch {
            repository.deletePreset(presetId)
        }
    }

    fun toggleFavorite(channel: TvChannel) {
        viewModelScope.launch {
            repository.toggleFavorite(channel)
        }
    }

    fun deleteChannel(channel: TvChannel) {
        viewModelScope.launch {
            repository.deleteChannel(channel.id)
        }
    }

    fun importM3uPlaylist(url: String) {
        viewModelScope.launch {
            modalState.update { it.copy(isImportingM3u = true, statusBannerMessage = null) }
            val res = repository.importM3uFromUrl(url)
            res.onSuccess { addedCount ->
                prefsStore.saveLastM3uUrl(url.trim())
                modalState.update {
                    it.copy(
                        isImportingM3u = false,
                        showM3uManager = false,
                        statusBannerMessage = if (addedCount > 0) {
                            "$addedCount yeni canlı kanal eklendi!"
                        } else {
                            "Liste güncellendi (yeni kanal bulunamadı)."
                        }
                    )
                }
            }.onFailure { err ->
                modalState.update {
                    it.copy(
                        isImportingM3u = false,
                        statusBannerMessage = err.message ?: "M3U listesi yüklenemedi"
                    )
                }
            }
        }
    }

    fun addCustomStream(name: String, url: String, category: String, targetSlot: Int?) {
        viewModelScope.launch {
            val res = repository.addCustomChannel(name, url, category)
            res.onSuccess { newId ->
                if (targetSlot != null && targetSlot in 0..3) {
                    val currentIds = uiState.value.slotChannels.mapIndexed { idx, ch ->
                        if (idx == targetSlot) newId else (ch?.id ?: (idx + 1L))
                    }
                    prefsStore.saveSlotChannels(currentIds)
                }
                modalState.update {
                    it.copy(
                        showM3uManager = false,
                        statusBannerMessage = "\"${name.ifBlank { "Özel Kanal" }}\" eklendi"
                    )
                }
            }.onFailure { err ->
                modalState.update {
                    it.copy(statusBannerMessage = err.message ?: "Kanal eklenemedi")
                }
            }
        }
    }

    fun setQualityCap(cap: VideoQualityCap) {
        viewModelScope.launch {
            prefsStore.saveQualityCap(cap)
        }
    }

    fun setResizePreference(pref: ResizePreference) {
        viewModelScope.launch {
            prefsStore.saveResizePreference(pref)
        }
    }

    fun reloadSlot(slotIndex: Int) {
        playerManager.reloadSlot(slotIndex)
    }

    fun reloadAllSlots() {
        playerManager.reloadAll()
        modalState.update { it.copy(statusBannerMessage = "4 yayın yeniden bağlanıyor...") }
    }

    fun openChannelPicker(slotIndex: Int) {
        modalState.update {
            it.copy(
                channelPickerForSlot = slotIndex.coerceIn(0, 3),
                showM3uManager = false,
                showSettingsDialog = false
            )
        }
    }

    fun closeChannelPicker() {
        modalState.update { it.copy(channelPickerForSlot = null) }
    }

    fun openM3uManager() {
        modalState.update {
            it.copy(
                showM3uManager = true,
                channelPickerForSlot = null,
                showSettingsDialog = false
            )
        }
    }

    fun closeM3uManager() {
        modalState.update { it.copy(showM3uManager = false) }
    }

    fun openSettingsDialog() {
        modalState.update {
            it.copy(
                showSettingsDialog = true,
                channelPickerForSlot = null,
                showM3uManager = false
            )
        }
    }

    fun closeSettingsDialog() {
        modalState.update { it.copy(showSettingsDialog = false) }
    }

    fun clearStatusBanner() {
        modalState.update { it.copy(statusBannerMessage = null) }
    }

    fun onAppStart() {
        playerManager.setPlaying(true)
    }

    fun onAppStop() {
        playerManager.setPlaying(false)
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.releaseAll()
    }
}
