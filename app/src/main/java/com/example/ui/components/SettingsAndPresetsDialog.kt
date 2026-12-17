package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ResizePreference
import com.example.data.model.VideoQualityCap
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SubtleBorder

@Composable
fun SettingsAndPresetsDialog(
    qualityCap: VideoQualityCap,
    resizePreference: ResizePreference,
    onSelectQualityCap: (VideoQualityCap) -> Unit,
    onSelectResizePreference: (ResizePreference) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { initialFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.74f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .clickable(enabled = false) {},
            color = DeepSlateSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ayarlar",
                            style = MaterialTheme.typography.headlineSmall,
                            color = BroadcastWhite
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .tvFocusHighlight(shape = CircleShape)
                            .testTag("close_settings_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = BroadcastWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Landscape 2-column ergonomic split: Quality on Left, Screen Fit on Right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1.25f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Video Kalitesi",
                            style = MaterialTheme.typography.titleSmall,
                            color = BroadcastWhite
                        )
                        VideoQualityCap.entries.forEachIndexed { index, cap ->
                            val selected = qualityCap == cap
                            val itemModifier = if (index == 0) {
                                Modifier.focusRequester(initialFocus)
                            } else {
                                Modifier
                            }
                            Surface(
                                color = if (selected) ElectricCyan.copy(alpha = 0.18f) else ElevatedGlass,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ElectricCyan else SubtleBorder
                                ),
                                modifier = itemModifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                    .focusable()
                                    .clickable { onSelectQualityCap(cap) }
                                    .testTag("quality_option_${cap.name}")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = cap.labelTr,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) ElectricCyan else BroadcastWhite
                                    )
                                    Text(
                                        text = cap.descriptionTr,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateMuted
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ekran Sığdırma",
                            style = MaterialTheme.typography.titleSmall,
                            color = BroadcastWhite
                        )
                        ResizePreference.entries.forEach { pref ->
                            val selected = resizePreference == pref
                            FilledTonalButton(
                                onClick = { onSelectResizePreference(pref) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (selected) ElectricCyan else ElevatedGlass,
                                    contentColor = if (selected) ObsidianBg else BroadcastWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                    .testTag("resize_option_${pref.name}")
                            ) {
                                Text(pref.labelTr, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
