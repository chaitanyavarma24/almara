package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ClothingItemEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.OutfitItemEntity
import com.example.data.model.ClothingStatus
import com.example.data.model.FormalityLevel
import com.example.data.model.OutfitSlot
import com.example.data.model.SmartOutfitSuggestion
import com.example.ui.components.BundledHeroArt
import com.example.ui.components.GarmentThumbnail
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalWardrobeColors

@Composable
fun OutfitStudioScreen(
    allItems: List<ClothingItemEntity>,
    outfits: List<OutfitEntity>,
    outfitItems: List<OutfitItemEntity>,
    suggestions: List<SmartOutfitSuggestion>,
    prefilledItemIds: List<String>,
    onConsumePrefill: () -> Unit,
    onSaveOutfit: (String?, String, String, String, String, Boolean, String, List<String>) -> Unit,
    onDuplicateOutfit: (OutfitEntity) -> Unit,
    onToggleFavorite: (OutfitEntity) -> Unit,
    onDeleteOutfit: (String) -> Unit,
    onWearOutfit: (OutfitEntity, List<String>) -> Unit,
    onOpenAiStylist: () -> Unit,
) {
    var editingOutfitId by remember { mutableStateOf<String?>(null) }
    var outfitName by remember { mutableStateOf("") }
    var occasion by remember { mutableStateOf("Casual") }
    var formality by remember { mutableStateOf(FormalityLevel.CASUAL.name) }
    var tags by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeSlotFilter by remember { mutableStateOf<OutfitSlot?>(null) }
    var onlyAvailableInPicker by remember { mutableStateOf(true) }

    LaunchedEffect(prefilledItemIds) {
        if (prefilledItemIds.isNotEmpty()) {
            selectedIds = prefilledItemIds
            onConsumePrefill()
        }
    }

    val pickerItems by remember(allItems, activeSlotFilter, onlyAvailableInPicker) {
        derivedStateOf {
            allItems.filter { item ->
                if (item.isArchived) return@filter false
                val availOk = !onlyAvailableInPicker || ClothingStatus.fromRaw(item.status).isAvailableForWear
                val slotOk = activeSlotFilter == null ||
                    OutfitSlot.inferFromGroup(item.categoryGroup, item.subcategory) == activeSlotFilter
                availOk && slotOk
            }
        }
    }

    val selectedGarments by remember(allItems, selectedIds) {
        derivedStateOf {
            selectedIds.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
        }
    }

    val occasions = listOf("Casual", "Work", "Formal", "Evening", "Travel", "Athletic", "Traditional")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Outfit Studio", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Compose looks from your real closet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onOpenAiStylist,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("studio_ai_stylist_btn"),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Stylist")
                }
            }
        }

        // Interactive Outfit Composition Preview Canvas
        item {
            GlassSurfaceCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (selectedGarments.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                        ) {
                            BundledHeroArt(
                                drawableRes = R.drawable.img_empty_outfit_studio,
                                contentDescription = "Empty outfit composition studio",
                                aspectRatio = 16f / 9f,
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.35f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Tap garments below to build an outfit",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "COMPOSITION (${selectedGarments.size} PIECE${if (selectedGarments.size == 1) "" else "S"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(selectedGarments, key = { it.id }) { g ->
                                Column(
                                    modifier = Modifier
                                        .width(88.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedIds = selectedIds - g.id },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    GarmentThumbnail(
                                        imagePath = g.imagePath,
                                        categoryGroup = g.categoryGroup,
                                        colorName = g.color,
                                        contentDescription = g.name,
                                        modifier = Modifier.size(84.dp),
                                        cornerRadius = 12.dp,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(g.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = outfitName,
                        onValueChange = { outfitName = it },
                        label = { Text("Outfit name") },
                        placeholder = { Text("e.g. Monochrome Office") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("outfit_name_input"),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(occasions) { occ ->
                            FilterChip(
                                selected = occasion == occ,
                                onClick = { occasion = occ },
                                label = { Text(occ) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("Tags (comma separated)") },
                        placeholder = { Text("minimal, layered, cool-weather") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (selectedIds.isNotEmpty()) {
                                    onSaveOutfit(
                                        editingOutfitId,
                                        outfitName.ifBlank { "$occasion Look" },
                                        occasion,
                                        formality,
                                        tags,
                                        false,
                                        notes,
                                        selectedIds,
                                    )
                                    editingOutfitId = null
                                    outfitName = ""
                                    tags = ""
                                    notes = ""
                                    selectedIds = emptyList()
                                }
                            },
                            enabled = selectedIds.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("save_outfit_button"),
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (editingOutfitId == null) "Save Outfit" else "Update Outfit")
                        }
                        if (selectedIds.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    editingOutfitId = null
                                    selectedIds = emptyList()
                                    outfitName = ""
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }
        }

        // Slot Picker
        item {
            SectionHeader(title = "Select Pieces")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = activeSlotFilter == null,
                        onClick = { activeSlotFilter = null },
                        label = { Text("All") },
                    )
                }
                items(OutfitSlot.entries) { slot ->
                    FilterChip(
                        selected = activeSlotFilter == slot,
                        onClick = { activeSlotFilter = if (activeSlotFilter == slot) null else slot },
                        label = { Text(slot.label) },
                    )
                }
                item {
                    FilterChip(
                        selected = onlyAvailableInPicker,
                        onClick = { onlyAvailableInPicker = !onlyAvailableInPicker },
                        label = { Text("Clean Only") },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (pickerItems.isEmpty()) {
                Text(
                    text = "No matching garments available. Add clothes in Closet or mark laundry ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(pickerItems, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        Column(
                            modifier = Modifier
                                .width(92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else LocalWardrobeColors.current.hairlineBorder,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                }
                                .padding(6.dp),
                        ) {
                            GarmentThumbnail(
                                imagePath = item.imagePath,
                                categoryGroup = item.categoryGroup,
                                colorName = item.color,
                                contentDescription = item.name,
                                modifier = Modifier.size(80.dp),
                                cornerRadius = 10.dp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(item.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.subcategory, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Smart engine picks
        if (suggestions.isNotEmpty()) {
            item {
                SectionHeader(title = "Smart Compatibility Picks")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(suggestions, key = { it.id }) { s ->
                        GlassSurfaceCard(
                            onClick = {
                                selectedIds = s.itemIds
                                outfitName = s.title
                                occasion = s.occasion
                            },
                            modifier = Modifier.width(232.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(s.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${s.occasion} · ${s.score}% compatibility", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(s.reasoning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }

        // Saved Outfits Library
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(title = "Saved Outfits (${outfits.size})")
        }
        if (outfits.isEmpty()) {
            item {
                GlassSurfaceCard {
                    Text(
                        text = "No saved outfits yet. Combine pieces above or ask the Gemini AI Stylist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(outfits, key = { it.id }) { outfit ->
                val linkedIds = outfitItems.filter { it.outfitId == outfit.id }.map { it.clothingItemId }
                val previewGarments = linkedIds.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
                val allReady = previewGarments.isNotEmpty() && previewGarments.all {
                    ClothingStatus.fromRaw(it.status).isAvailableForWear
                }
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(outfit.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${outfit.occasion} · Worn ${outfit.wearCount}× · " +
                                        if (allReady) "All clean" else "Has unavailable piece",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (allReady) LocalWardrobeColors.current.statusAvailable else LocalWardrobeColors.current.statusLaundry,
                                )
                            }
                            Row {
                                IconButton(onClick = { onToggleFavorite(outfit) }) {
                                    Icon(
                                        if (outfit.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite outfit",
                                        tint = if (outfit.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDuplicateOutfit(outfit) }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate outfit")
                                }
                                IconButton(onClick = { onDeleteOutfit(outfit.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete outfit", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(previewGarments, key = { it.id }) { g ->
                                GarmentThumbnail(
                                    imagePath = g.imagePath,
                                    categoryGroup = g.categoryGroup,
                                    colorName = g.color,
                                    contentDescription = g.name,
                                    modifier = Modifier.size(56.dp),
                                    cornerRadius = 10.dp,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onWearOutfit(outfit, linkedIds) },
                                enabled = linkedIds.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Wear Today")
                            }
                            OutlinedButton(
                                onClick = {
                                    editingOutfitId = outfit.id
                                    outfitName = outfit.name
                                    occasion = outfit.occasion
                                    tags = outfit.tagsCsv
                                    notes = outfit.notes
                                    selectedIds = linkedIds
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("Edit")
                            }
                        }
                    }
                }
            }
        }
    }
}
