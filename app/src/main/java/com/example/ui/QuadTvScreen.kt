package com.example.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ChannelPickerOverlay
import com.example.ui.components.ControlDock
import com.example.ui.components.SettingsAndPresetsDialog
import com.example.ui.components.VideoTile
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.delay

@Composable
fun QuadTvScreen(
    viewModel: QuadTvViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var isHudVisible by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(0L) }
    var initialFocusSettled by remember { mutableStateOf(false) }
    var wasModalOpen by remember { mutableStateOf(false) }

    val slotFocusRequesters = remember { List(4) { FocusRequester() } }
    val dockFocusRequester = remember { FocusRequester() }

    val anyModalOpen = uiState.channelPickerForSlot != null ||
        uiState.showSettingsDialog

    // Auto-hide HUD after 5 seconds of inactivity when no modal is open
    LaunchedEffect(lastInteractionMs, isHudVisible, anyModalOpen) {
        if (isHudVisible && !anyModalOpen) {
            delay(5000L)
            if (System.currentTimeMillis() - lastInteractionMs >= 4800L) {
                isHudVisible = false
            }
        }
    }

    // Auto-dismiss status banner after 3 seconds
    LaunchedEffect(uiState.statusBannerMessage) {
        if (uiState.statusBannerMessage != null) {
            delay(3000L)
            viewModel.clearStatusBanner()
        }
    }

    // Request initial D-pad focus silently without waking HUD on launch
    LaunchedEffect(Unit) {
        runCatching { slotFocusRequesters[0].requestFocus() }
        delay(350L)
        initialFocusSettled = true
    }

    // Restore D-pad focus cleanly to the active video tile when closing any modal
    LaunchedEffect(anyModalOpen) {
        if (wasModalOpen && !anyModalOpen) {
            delay(80L)
            val target = uiState.focusedSlot.coerceIn(0, 3)
            runCatching { slotFocusRequesters[target].requestFocus() }
        }
        wasModalOpen = anyModalOpen
    }

    val recordInteraction: () -> Unit = {
        lastInteractionMs = System.currentTimeMillis()
        if (!isHudVisible) {
            isHudVisible = true
        }
    }

    // Back key hides HUD when awake
    BackHandler(enabled = !anyModalOpen && isHudVisible) {
        isHudVisible = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }

                if (anyModalOpen) {
                    lastInteractionMs = System.currentTimeMillis()
                    return@onPreviewKeyEvent false
                }

                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> {
                        recordInteraction()
                        viewModel.selectAudioSlot(0)
                        true
                    }
                    KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> {
                        recordInteraction()
                        viewModel.selectAudioSlot(1)
                        true
                    }
                    KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> {
                        recordInteraction()
                        viewModel.selectAudioSlot(2)
                        true
                    }
                    KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> {
                        recordInteraction()
                        viewModel.selectAudioSlot(3)
                        true
                    }
                    KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0,
                    KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE, KeyEvent.KEYCODE_M -> {
                        recordInteraction()
                        viewModel.toggleMuteAll()
                        true
                    }
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> {
                        lastInteractionMs = System.currentTimeMillis()
                        viewModel.cycleChannelForSlot(uiState.focusedSlot, +1)
                        true
                    }
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> {
                        lastInteractionMs = System.currentTimeMillis()
                        viewModel.cycleChannelForSlot(uiState.focusedSlot, -1)
                        true
                    }
                    KeyEvent.KEYCODE_GUIDE, KeyEvent.KEYCODE_TV, KeyEvent.KEYCODE_DVR,
                    KeyEvent.KEYCODE_PROG_BLUE -> {
                        recordInteraction()
                        viewModel.openChannelPicker(uiState.focusedSlot)
                        true
                    }
                    KeyEvent.KEYCODE_SETTINGS, KeyEvent.KEYCODE_PROG_YELLOW -> {
                        recordInteraction()
                        viewModel.openSettingsDialog()
                        true
                    }
                    KeyEvent.KEYCODE_PROG_RED, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        recordInteraction()
                        viewModel.reloadSlot(uiState.focusedSlot)
                        true
                    }
                    KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                        lastInteractionMs = System.currentTimeMillis()
                        isHudVisible = !isHudVisible
                        true
                    }
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                        if (isHudVisible) {
                            isHudVisible = false
                            true
                        } else {
                            false
                        }
                    }
                    else -> {
                        recordInteraction()
                        false
                    }
                }
            }
    ) {
        // Fixed, Seamless Full-Bleed Landscape 2x2 Video Wall (0.dp gap, 0.dp outer margins)
        val tileGap = 0.dp

        @Composable
        fun RenderTile(slotIndex: Int, tileModifier: Modifier) {
            val navModifier = tileModifier.focusProperties {
                when (slotIndex) {
                    0 -> {
                        right = slotFocusRequesters[1]
                        down = slotFocusRequesters[2]
                    }
                    1 -> {
                        left = slotFocusRequesters[0]
                        down = slotFocusRequesters[3]
                    }
                    2 -> {
                        up = slotFocusRequesters[0]
                        right = slotFocusRequesters[3]
                        down = if (isHudVisible) dockFocusRequester else FocusRequester.Default
                    }
                    3 -> {
                        up = slotFocusRequesters[1]
                        left = slotFocusRequesters[2]
                        down = if (isHudVisible) dockFocusRequester else FocusRequester.Default
                    }
                }
            }

            VideoTile(
                slotIndex = slotIndex,
                channel = uiState.slotChannels.getOrNull(slotIndex),
                player = viewModel.playerManager.players[slotIndex],
                telemetry = uiState.telemetry[slotIndex],
                isAudioActive = uiState.activeAudioSlot == slotIndex,
                isAllMuted = uiState.isAllMuted,
                isHudVisible = isHudVisible,
                resizePreference = uiState.resizePreference,
                qualityCap = uiState.qualityCap,
                focusRequester = slotFocusRequesters[slotIndex],
                onSelectAudio = { viewModel.selectAudioSlot(slotIndex) },
                onTileFocused = {
                    viewModel.updateFocusedSlot(slotIndex)
                    if (initialFocusSettled) {
                        recordInteraction()
                    }
                },
                onOpenChannelPicker = { viewModel.openChannelPicker(slotIndex) },
                onReloadSlot = { viewModel.reloadSlot(slotIndex) },
                onOpenYouTubeEmbed = { viewModel.playerManager.openSlotInYouTubeEmbed(slotIndex) },
                onEmbedError = { err ->
                    viewModel.playerManager.reportEmbedStatus(slotIndex, isError = true, message = err)
                },
                onUserInteraction = recordInteraction,
                modifier = navModifier
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(tileGap)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(tileGap)
            ) {
                RenderTile(0, Modifier.weight(1f).fillMaxHeight())
                RenderTile(1, Modifier.weight(1f).fillMaxHeight())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(tileGap)
            ) {
                RenderTile(2, Modifier.weight(1f).fillMaxHeight())
                RenderTile(3, Modifier.weight(1f).fillMaxHeight())
            }
        }

        // Minimal Control Bar (Only shown when remote moves or screen is touched)
        AnimatedVisibility(
            visible = isHudVisible && !anyModalOpen,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            ControlDock(
                activeAudioSlot = uiState.activeAudioSlot,
                isAllMuted = uiState.isAllMuted,
                focusedSlot = uiState.focusedSlot,
                firstDockFocusRequester = dockFocusRequester,
                returnToWallFocusRequester = slotFocusRequesters[uiState.focusedSlot.coerceIn(0, 3)],
                onSelectAudioSlot = { slot ->
                    recordInteraction()
                    viewModel.selectAudioSlot(slot)
                },
                onToggleMuteAll = {
                    recordInteraction()
                    viewModel.toggleMuteAll()
                },
                onOpenChannelPicker = { slot ->
                    recordInteraction()
                    viewModel.openChannelPicker(slot)
                },
                onReloadAll = {
                    recordInteraction()
                    viewModel.reloadAllSlots()
                },
                onOpenSettings = {
                    recordInteraction()
                    viewModel.openSettingsDialog()
                },
                onUserInteraction = recordInteraction
            )
        }

        // Brief feedback toast banner
        AnimatedVisibility(
            visible = uiState.statusBannerMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
        ) {
            uiState.statusBannerMessage?.let { msg ->
                Surface(
                    color = ElevatedGlass.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        color = BroadcastWhite,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Overlays & Modals
        uiState.channelPickerForSlot?.let { slotIdx ->
            ChannelPickerOverlay(
                initialSlotIndex = slotIdx,
                slotChannels = uiState.slotChannels,
                allChannels = uiState.channels,
                onAssignChannel = { slot, ch -> viewModel.assignChannelToSlot(slot, ch) },
                onToggleFavorite = { ch -> viewModel.toggleFavorite(ch) },
                onDeleteChannel = { ch -> viewModel.deleteChannel(ch) },
                onDismiss = { viewModel.closeChannelPicker() }
            )
        }

        if (uiState.showSettingsDialog) {
            SettingsAndPresetsDialog(
                qualityCap = uiState.qualityCap,
                resizePreference = uiState.resizePreference,
                onSelectQualityCap = { cap -> viewModel.setQualityCap(cap) },
                onSelectResizePreference = { pref -> viewModel.setResizePreference(pref) },
                onDismiss = { viewModel.closeSettingsDialog() }
            )
        }
    }
}
