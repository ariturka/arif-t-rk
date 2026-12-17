package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder

@Composable
fun ControlDock(
    activeAudioSlot: Int,
    isAllMuted: Boolean,
    focusedSlot: Int,
    firstDockFocusRequester: FocusRequester,
    returnToWallFocusRequester: FocusRequester,
    onSelectAudioSlot: (Int) -> Unit,
    onToggleMuteAll: () -> Unit,
    onOpenChannelPicker: (Int) -> Unit,
    onReloadAll: () -> Unit,
    onOpenSettings: () -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionUp) {
                    onUserInteraction()
                    runCatching { returnToWallFocusRequester.requestFocus() }
                    true
                } else {
                    false
                }
            },
        color = DeepSlateSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Audio Slot 1-4 + Mute
            Surface(
                color = ObsidianBg.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.6f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (slot in 0..3) {
                        val active = !isAllMuted && activeAudioSlot == slot
                        val slotModifier = if (slot == 0) {
                            Modifier
                                .focusRequester(firstDockFocusRequester)
                                .focusProperties { up = returnToWallFocusRequester }
                        } else {
                            Modifier.focusProperties { up = returnToWallFocusRequester }
                        }

                        FilledTonalButton(
                            onClick = { onSelectAudioSlot(slot) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (active) EmeraldSignal else ElevatedGlass,
                                contentColor = if (active) ObsidianBg else BroadcastWhite
                            ),
                            modifier = slotModifier
                                .tvFocusHighlight(
                                    shape = RoundedCornerShape(10.dp),
                                    onFocused = onUserInteraction
                                )
                                .testTag("dock_audio_slot_$slot")
                        ) {
                            Text("${slot + 1}")
                        }
                    }

                    IconButton(
                        onClick = onToggleMuteAll,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (isAllMuted) LiveCrimson.copy(alpha = 0.28f) else ElevatedGlass,
                            contentColor = if (isAllMuted) LiveCrimson else BroadcastWhite
                        ),
                        modifier = Modifier
                            .focusProperties { up = returnToWallFocusRequester }
                            .tvFocusHighlight(
                                shape = CircleShape,
                                onFocused = onUserInteraction
                            )
                            .testTag("dock_mute_all_button")
                    ) {
                        Icon(
                            imageVector = if (isAllMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = "Sessiz",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Channel Picker
            OutlinedButton(
                onClick = { onOpenChannelPicker(focusedSlot) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .focusProperties { up = returnToWallFocusRequester }
                    .tvFocusHighlight(
                        shape = RoundedCornerShape(12.dp),
                        onFocused = onUserInteraction
                    )
                    .testTag("dock_channels_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kanallar", color = BroadcastWhite)
            }

            // Reload All
            IconButton(
                onClick = onReloadAll,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = ElevatedGlass,
                    contentColor = BroadcastWhite
                ),
                modifier = Modifier
                    .focusProperties { up = returnToWallFocusRequester }
                    .tvFocusHighlight(
                        shape = CircleShape,
                        onFocused = onUserInteraction
                    )
                    .testTag("dock_reload_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Yenile"
                )
            }

            // Quality & Screen Settings
            IconButton(
                onClick = onOpenSettings,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = ElevatedGlass,
                    contentColor = BroadcastWhite
                ),
                modifier = Modifier
                    .focusProperties { up = returnToWallFocusRequester }
                    .tvFocusHighlight(
                        shape = CircleShape,
                        onFocused = onUserInteraction
                    )
                    .testTag("dock_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Ayarlar"
                )
            }
        }
    }
}
