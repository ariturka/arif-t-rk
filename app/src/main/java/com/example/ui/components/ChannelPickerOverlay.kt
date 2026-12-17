package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.TvChannel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedGlass
import com.example.ui.theme.ElevatedGlassHigh
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SubtleBorder

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelPickerOverlay(
    initialSlotIndex: Int,
    slotChannels: List<TvChannel?>,
    allChannels: List<TvChannel>,
    onAssignChannel: (slotIndex: Int, channel: TvChannel) -> Unit,
    onToggleFavorite: (TvChannel) -> Unit,
    onDeleteChannel: (TvChannel) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var targetSlot by remember(initialSlotIndex) { mutableIntStateOf(initialSlotIndex) }
    var selectedCategory by remember { mutableStateOf("Tümü") }
    var searchQuery by remember { mutableStateOf("") }

    val firstChannelFocus = remember { FocusRequester() }
    val firstSlotFocus = remember { FocusRequester() }

    val categories = remember(allChannels) {
        val dynamic = allChannels.map { it.category }.distinct().sorted()
        listOf("Tümü", "Favoriler") + dynamic
    }

    val filteredChannels = remember(allChannels, selectedCategory, searchQuery) {
        allChannels.filter { ch ->
            val matchesCategory = when (selectedCategory) {
                "Tümü" -> true
                "Favoriler" -> ch.isFavorite
                else -> ch.category.equals(selectedCategory, ignoreCase = true)
            }
            val matchesQuery = searchQuery.isBlank() ||
                ch.name.contains(searchQuery, ignoreCase = true) ||
                ch.category.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    LaunchedEffect(Unit) {
        runCatching {
            if (filteredChannels.isNotEmpty()) {
                firstChannelFocus.requestFocus()
            } else {
                firstSlotFocus.requestFocus()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .fillMaxWidth()
                .widthIn(max = 880.dp)
                .heightIn(max = 520.dp)
                .clickable(enabled = false) {},
            color = DeepSlateSurface.copy(alpha = 0.97f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kanal Seç • Ekran ${targetSlot + 1}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BroadcastWhite
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .tvFocusHighlight(shape = CircleShape)
                            .testTag("close_channel_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = BroadcastWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))

                // Ergonomic Landscape 2-Pane Body
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left Pane: 2x2 Mirror Screen Selector + Search + Category Filters
                    Column(
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 2x2 Grid mirroring the physical TV screens
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0..1, 2..3).forEach { rowSlots ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowSlots.forEach { slot ->
                                        val selected = targetSlot == slot
                                        val slotChannelName = slotChannels.getOrNull(slot)?.name ?: "Boş"
                                        val slotMod = if (slot == 0) {
                                            Modifier.focusRequester(firstSlotFocus)
                                        } else {
                                            Modifier
                                        }
                                        FilledTonalButton(
                                            onClick = { targetSlot = slot },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = if (selected) ElectricCyan else ElevatedGlass,
                                                contentColor = if (selected) ObsidianBg else BroadcastWhite
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = slotMod
                                                .weight(1f)
                                                .tvFocusHighlight(shape = RoundedCornerShape(10.dp))
                                                .testTag("picker_slot_tab_$slot")
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "Ekran ${slot + 1}",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                Text(
                                                    text = slotChannelName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Kanal ara...", color = SlateMuted) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = SlateMuted
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = SubtleBorder,
                                focusedTextColor = BroadcastWhite,
                                unfocusedTextColor = BroadcastWhite,
                                focusedContainerColor = ObsidianBg.copy(alpha = 0.6f),
                                unfocusedContainerColor = ObsidianBg.copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("channel_search_input")
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                val isSelected = selectedCategory == cat
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCyan,
                                        selectedLabelColor = ObsidianBg,
                                        containerColor = ElevatedGlass,
                                        labelColor = BroadcastWhite
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = SubtleBorder
                                    ),
                                    modifier = Modifier
                                        .tvFocusHighlight(shape = RoundedCornerShape(8.dp))
                                        .testTag("category_chip_$cat")
                                )
                            }
                        }
                    }

                    // Right Pane: 2-Column Landscape Channel Grid
                    if (filteredChannels.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(0.62f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Kanal bulunamadı",
                                style = MaterialTheme.typography.bodyLarge,
                                color = SlateMuted
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 190.dp),
                            modifier = Modifier
                                .weight(0.62f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            itemsIndexed(filteredChannels, key = { _, ch -> ch.id }) { index, channel ->
                                val assignedSlots = slotChannels.mapIndexedNotNull { idx, ch ->
                                    if (ch?.id == channel.id) idx + 1 else null
                                }
                                ChannelPickerCard(
                                    channel = channel,
                                    assignedSlots = assignedSlots,
                                    onSelect = { onAssignChannel(targetSlot, channel) },
                                    onToggleFavorite = { onToggleFavorite(channel) },
                                    onDelete = if (channel.isCustom) {
                                        { onDeleteChannel(channel) }
                                    } else {
                                        null
                                    },
                                    modifier = if (index == 0) {
                                        Modifier.focusRequester(firstChannelFocus)
                                    } else {
                                        Modifier
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelPickerCard(
    channel: TvChannel,
    assignedSlots: List<Int>,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (assignedSlots.isNotEmpty()) ElevatedGlassHigh else ElevatedGlass,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (assignedSlots.isNotEmpty()) EmeraldSignal.copy(alpha = 0.7f) else SubtleBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
            .focusable()
            .clickable(onClick = onSelect)
            .testTag("channel_row_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ObsidianBg.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = "${channel.name} logosu",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = BroadcastWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = channel.category,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (assignedSlots.isNotEmpty()) {
                        Surface(
                            color = EmeraldSignal.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "E${assignedSlots.joinToString(",")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSignal,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.tvFocusHighlight(shape = CircleShape)
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (channel.isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                    tint = if (channel.isFavorite) AmberGold else SlateMuted
                )
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.tvFocusHighlight(shape = CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Sil",
                        tint = LiveCrimson
                    )
                }
            }
        }
    }
}
