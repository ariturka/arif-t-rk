package com.example.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.PlaybackEngineMode
import com.example.data.model.ResizePreference
import com.example.data.model.SlotPlaybackStatus
import com.example.data.model.SlotTelemetry
import com.example.data.model.TvChannel
import com.example.data.model.VideoQualityCap
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SubtleBorder

@OptIn(UnstableApi::class)
@Composable
fun VideoTile(
    slotIndex: Int,
    channel: TvChannel?,
    player: ExoPlayer,
    telemetry: SlotTelemetry,
    isAudioActive: Boolean,
    isAllMuted: Boolean,
    isHudVisible: Boolean,
    resizePreference: ResizePreference,
    qualityCap: VideoQualityCap,
    focusRequester: FocusRequester,
    onSelectAudio: () -> Unit,
    onTileFocused: () -> Unit,
    onOpenChannelPicker: () -> Unit,
    onReloadSlot: () -> Unit,
    onOpenYouTubeEmbed: () -> Unit,
    onEmbedError: (String) -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isHudVisible && isFocused) ElectricCyan else Color.Transparent,
        label = "tileBorderColor"
    )

    val borderWidth by animateDpAsState(
        targetValue = if (isHudVisible && isFocused) 2.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tileBorderWidth"
    )

    val tileShape = RectangleShape

    Box(
        modifier = modifier
            .clip(tileShape)
            .background(ObsidianBg)
            .border(width = borderWidth, color = borderColor, shape = tileShape)
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) {
                    onTileFocused()
                }
            }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter ||
                        event.key == Key.Enter ||
                        event.key == Key.NumPadEnter)
                ) {
                    onUserInteraction()
                    onSelectAudio()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .clickable {
                onUserInteraction()
                onSelectAudio()
            }
            .testTag("slot_tile_$slotIndex")
    ) {
        if (telemetry.engineMode == PlaybackEngineMode.YOUTUBE_EMBED && !telemetry.videoId.isNullOrBlank()) {
            YouTubeEmbedView(
                videoId = telemetry.videoId,
                isMuted = !isAudioActive || isAllMuted,
                qualityHint = qualityCap.youtubeQualityHint,
                onEmbedError = onEmbedError,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    val view = LayoutInflater.from(ctx)
                        .inflate(R.layout.tv_player_view, null, false) as PlayerView
                    view.player = player
                    view.resizeMode = when (resizePreference) {
                        ResizePreference.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        ResizePreference.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        ResizePreference.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    view
                },
                update = { view ->
                    if (view.player !== player) {
                        view.player = player
                    }
                    val targetResize = when (resizePreference) {
                        ResizePreference.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        ResizePreference.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        ResizePreference.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    if (view.resizeMode != targetResize) {
                        view.resizeMode = targetResize
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        DisposableEffect(player) {
            onDispose {
                // Player lifecycle is owned by QuadPlayerManager in ViewModel
            }
        }

        // Empty slot state
        if (channel == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.9f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = "Boş ekran",
                    tint = SlateMuted,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Ekran ${slotIndex + 1} Boş",
                    style = MaterialTheme.typography.titleMedium,
                    color = BroadcastWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onOpenChannelPicker,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .tvFocusHighlight(shape = RoundedCornerShape(20.dp))
                        .testTag("empty_slot_pick_button_$slotIndex")
                ) {
                    Text("Kanal Seç")
                }
            }
        }

        // Buffering indicator
        if (channel != null && telemetry.status == SlotPlaybackStatus.BUFFERING) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = ElectricCyan,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${channel.name} yükleniyor...",
                        style = MaterialTheme.typography.labelMedium,
                        color = BroadcastWhite
                    )
                }
            }
        }

        // Error overlay with recovery actions
        if (channel != null && telemetry.status == SlotPlaybackStatus.ERROR) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.86f))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Yayın hatası",
                        tint = AmberGold,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = BroadcastWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = telemetry.errorMessage ?: "Yayın açılamadı",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onReloadSlot,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .tvFocusHighlight(shape = RoundedCornerShape(20.dp))
                                .testTag("retry_slot_button_$slotIndex")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Yenile", style = MaterialTheme.typography.labelLarge)
                        }
                        if (!telemetry.videoId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onOpenYouTubeEmbed,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .tvFocusHighlight(shape = RoundedCornerShape(20.dp))
                                    .testTag("embed_slot_button_$slotIndex")
                            ) {
                                Text(
                                    "Web",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenChannelPicker,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier
                                .tvFocusHighlight(shape = RoundedCornerShape(20.dp))
                                .testTag("error_pick_slot_button_$slotIndex")
                        ) {
                            Text(
                                "Kanal",
                                style = MaterialTheme.typography.labelLarge,
                                color = BroadcastWhite
                            )
                        }
                    }
                }
            }
        }

        // Minimal screen label shown ONLY when menu/HUD is awake
        if (isHudVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.78f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (isFocused) ElectricCyan else ElevatedGlass.copy(alpha = 0.9f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${slotIndex + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isFocused) ObsidianBg else BroadcastWhite
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = channel?.name ?: "Boş",
                        style = MaterialTheme.typography.titleSmall,
                        color = BroadcastWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isAudioActive && !isAllMuted) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Aktif ses",
                        tint = EmeraldSignal,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
