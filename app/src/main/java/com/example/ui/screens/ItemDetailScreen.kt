package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ClothingItemEntity
import com.example.data.local.ItemStatusHistoryEntity
import com.example.data.model.ClothingStatus
import com.example.data.model.FormalityLevel
import com.example.data.repository.formatEpochMillisShort
import com.example.ui.components.FabricWeave
import com.example.ui.components.GarmentRackVisual
import com.example.ui.components.GarmentThumbnail
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalWardrobeColors
import java.util.Locale

@Composable
fun ItemDetailScreen(
    item: ClothingItemEntity?,
    history: List<ItemStatusHistoryEntity>,
    onBack: () -> Unit,
    onToggleFavorite: (ClothingItemEntity) -> Unit,
    onMarkWorn: (ClothingItemEntity) -> Unit,
    onChangeStatus: (String, ClothingStatus) -> Unit,
    onReserveForEvent: () -> Unit,
    onAddToOutfit: (String) -> Unit,
    onEdit: (ClothingItemEntity) -> Unit,
    onDelete: (ClothingItemEntity) -> Unit,
) {
    BackHandler { onBack() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var show3DHanger by remember { mutableStateOf(true) }
    var drapePhotoIn3D by remember { mutableStateOf(true) }

    if (item == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Text("Garment not found", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    val status = ClothingStatus.fromRaw(item.status)
    val costPerWear = if (item.price != null && item.wearCount > 0) {
        String.format(Locale.getDefault(), "%.2f", item.price / item.wearCount)
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Garment Profile",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onToggleFavorite(item) }) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Toggle favorite",
                    tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onEdit(item) }, modifier = Modifier.testTag("detail_edit_button")) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit garment")
            }
            IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.testTag("detail_delete_button")) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete garment", tint = MaterialTheme.colorScheme.error)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero interactive 3D textured/draped garment showcase
            item {
                val hasPhoto = !item.imagePath.isNullOrBlank()
                val weave = remember(item.fabric, item.subcategory, item.name) {
                    FabricWeave.infer(item.fabric, item.subcategory, item.name)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(296.dp)
                            .background(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(22.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (show3DHanger) {
                            GarmentRackVisual(
                                imagePath = item.imagePath,
                                categoryGroup = item.categoryGroup,
                                subcategory = item.subcategory,
                                colorName = item.color,
                                contentDescription = item.name,
                                fabric = item.fabric,
                                itemName = item.name,
                                drapePhotoIn3D = drapePhotoIn3D,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 10.dp),
                            )
                        } else {
                            GarmentThumbnail(
                                imagePath = item.imagePath,
                                categoryGroup = item.categoryGroup,
                                colorName = item.color,
                                contentDescription = item.name,
                                subcategory = item.subcategory,
                                fabric = item.fabric,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 22.dp,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = show3DHanger && drapePhotoIn3D,
                                onClick = {
                                    show3DHanger = true
                                    drapePhotoIn3D = true
                                },
                                label = { Text(if (hasPhoto) "3D Drape" else "3D Textured", maxLines = 1) },
                            )
                            if (hasPhoto) {
                                FilterChip(
                                    selected = show3DHanger && !drapePhotoIn3D,
                                    onClick = {
                                        show3DHanger = true
                                        drapePhotoIn3D = false
                                    },
                                    label = { Text("On Hanger", maxLines = 1) },
                                )
                                FilterChip(
                                    selected = !show3DHanger,
                                    onClick = { show3DHanger = false },
                                    label = { Text("Full Photo", maxLines = 1) },
                                )
                            }
                        }
                        if (!hasPhoto) {
                            Text(
                                text = weave.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Title & status
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(status = status)
                    }
                    Text(
                        text = "ID: ${item.id.take(8).uppercase()} · ${item.subcategory}" +
                            if (item.quantity > 1) " · Qty ${item.quantity}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalWardrobeColors.current.subtleText,
                    )
                }
            }

            // Quick Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onMarkWorn(item) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("detail_mark_worn"),
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Worn")
                        }
                        OutlinedButton(
                            onClick = { onChangeStatus(item.id, ClothingStatus.LAUNDRY_BASKET) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("detail_send_laundry"),
                        ) {
                            Icon(Icons.Outlined.LocalLaundryService, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("To Laundry")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onAddToOutfit(item.id) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add to Outfit")
                        }
                        OutlinedButton(
                            onClick = onReserveForEvent,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reserve")
                        }
                    }
                }
            }

            // Lifecycle status switcher
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Update Lifecycle Status", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ClothingStatus.entries) { option ->
                                FilterChip(
                                    selected = status == option,
                                    onClick = { onChangeStatus(item.id, option) },
                                    label = { Text(option.label) },
                                )
                            }
                        }
                    }
                }
            }

            // Specs & Usage stats
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Garment Details", style = MaterialTheme.typography.titleMedium)
                        DetailRow("Total Wears", "${item.wearCount}")
                        DetailRow("Laundry Cycles", "${item.laundryCount}")
                        DetailRow("Last Worn", formatEpochMillisShort(item.lastWornEpochMillis))
                        if (item.color.isNotBlank()) DetailRow("Color", item.color)
                        if (item.brand.isNotBlank()) DetailRow("Brand", item.brand)
                        if (item.size.isNotBlank()) DetailRow("Size", item.size)
                        if (item.fabric.isNotBlank()) DetailRow("Fabric", item.fabric)
                        DetailRow("Formality", FormalityLevel.fromRaw(item.formality).label)
                        if (item.storageLocation.isNotBlank()) DetailRow("Location", item.storageLocation)
                        if (item.price != null) DetailRow("Purchase Price", String.format(Locale.getDefault(), "%.2f", item.price))
                        if (costPerWear != null) DetailRow("Cost per Wear", costPerWear)
                        if (item.careInstructions.isNotBlank()) DetailRow("Care", item.careInstructions)
                        if (item.notes.isNotBlank()) {
                            HorizontalDivider(color = LocalWardrobeColors.current.hairlineBorder)
                            Text("Notes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(item.notes, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Archive shortcut
            item {
                OutlinedButton(
                    onClick = {
                        val next = if (item.isArchived) ClothingStatus.AVAILABLE else ClothingStatus.ARCHIVED
                        onChangeStatus(item.id, next)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (item.isArchived) "Restore from Archive" else "Archive Garment")
                }
            }

            // Status History Timeline
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Status History", style = MaterialTheme.typography.titleMedium)
                        if (history.isEmpty()) {
                            Text(
                                "No lifecycle changes recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            history.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${entry.fromStatus.replace('_', ' ')} → ${entry.toStatus.replace('_', ' ')}",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                        if (entry.note.isNotBlank()) {
                                            Text(
                                                text = entry.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatEpochMillisShort(entry.timestamp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LocalWardrobeColors.current.subtleText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${item.name}?") },
            text = { Text("This removes the garment from your closet. Past wear logs will keep their historical snapshot.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(item)
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
    }
}
