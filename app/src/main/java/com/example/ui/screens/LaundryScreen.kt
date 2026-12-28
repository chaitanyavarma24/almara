package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DryCleaning
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.PlaylistAddCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CareInstructionEntity
import com.example.data.local.ClothingItemEntity
import com.example.data.local.LaundryBatchEntity
import com.example.data.model.CategoryGroup
import com.example.data.model.ClothingStatus
import com.example.data.repository.formatEpochMillisShort
import com.example.ui.components.GarmentThumbnail
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusAccentColor

@Composable
fun LaundryScreen(
    allItems: List<ClothingItemEntity>,
    batches: List<LaundryBatchEntity>,
    carePresets: List<CareInstructionEntity>,
    onBulkMove: (List<String>, ClothingStatus, String) -> Unit,
    onCreateBatch: (String, List<String>, String, ClothingStatus) -> Unit,
    onAdvanceBatch: (LaundryBatchEntity, ClothingStatus) -> Unit,
    onOpenItemDetail: (String) -> Unit,
) {
    var stageFilter by remember { mutableStateOf<ClothingStatus?>(null) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDialog by remember { mutableStateOf(false) }

    val laundryItems by remember(allItems, stageFilter, categoryFilter) {
        derivedStateOf {
            allItems.filter { item ->
                val s = ClothingStatus.fromRaw(item.status)
                val inQueue = s.isInLaundryFlow || s == ClothingStatus.WORN
                val matchesStage = stageFilter == null || s == stageFilter
                val matchesCat = categoryFilter == null || item.categoryGroup == categoryFilter
                !item.isArchived && inQueue && matchesStage && matchesCat
            }
        }
    }

    val stageCounts by remember(allItems) {
        derivedStateOf {
            ClothingStatus.laundryStatuses.associateWith { st ->
                allItems.count { !it.isArchived && it.status == st.name }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Laundry Manager", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "${laundryItems.size} item${if (laundryItems.size == 1) "" else "s"} in care queue",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (laundryItems.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        selectedIds = if (selectedIds.size == laundryItems.size) {
                            emptySet()
                        } else {
                            laundryItems.map { it.id }.toSet()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (selectedIds.size == laundryItems.size) "Clear" else "Select All")
                }
            }
        }

        // Stage count summary chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = stageFilter == null,
                    onClick = { stageFilter = null },
                    label = { Text("All Care") },
                )
            }
            item {
                FilterChip(
                    selected = stageFilter == ClothingStatus.WORN,
                    onClick = { stageFilter = if (stageFilter == ClothingStatus.WORN) null else ClothingStatus.WORN },
                    label = { Text("Worn (${allItems.count { !it.isArchived && it.status == ClothingStatus.WORN.name }})") },
                )
            }
            items(ClothingStatus.laundryStatuses) { st ->
                val count = stageCounts[st] ?: 0
                FilterChip(
                    selected = stageFilter == st,
                    onClick = { stageFilter = if (stageFilter == st) null else st },
                    label = { Text("${st.label} ($count)") },
                )
            }
        }

        // Category filter
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(CategoryGroup.entries) { group ->
                FilterChip(
                    selected = categoryFilter == group.name,
                    onClick = { categoryFilter = if (categoryFilter == group.name) null else group.name },
                    label = { Text(group.label) },
                )
            }
        }

        // Bulk action bar when items selected
        if (selectedIds.isNotEmpty()) {
            GlassSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        TextButton(onClick = { showBatchDialog = true }, modifier = Modifier.testTag("create_laundry_batch_btn")) {
                            Text("Create Batch")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val targets = listOf(
                            ClothingStatus.LAUNDRY_BASKET,
                            ClothingStatus.WASHING,
                            ClothingStatus.DRYING,
                            ClothingStatus.IRONING,
                            ClothingStatus.READY_TO_STORE,
                            ClothingStatus.AVAILABLE,
                        )
                        items(targets) { target ->
                            Button(
                                onClick = {
                                    onBulkMove(selectedIds.toList(), target, "")
                                    selectedIds = emptySet()
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    if (target == ClothingStatus.AVAILABLE) "Return to Closet" else target.label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (laundryItems.isEmpty()) {
                item {
                    GlassSurfaceCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalLaundryService,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("Laundry queue is clear", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "When you mark garments worn or send them to the basket, manage bulk washing, drying, and ironing cycles here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(laundryItems, key = { it.id }) { item ->
                    val checked = item.id in selectedIds
                    val status = ClothingStatus.fromRaw(item.status)
                    GlassSurfaceCard(
                        onClick = { onOpenItemDetail(item.id) },
                        borderColor = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedIds = if (it) selectedIds + item.id else selectedIds - item.id
                                },
                            )
                            GarmentThumbnail(
                                imagePath = item.imagePath,
                                categoryGroup = item.categoryGroup,
                                colorName = item.color,
                                contentDescription = item.name,
                                modifier = Modifier.size(54.dp),
                                cornerRadius = 12.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${item.subcategory} · Washed ${item.laundryCount}×",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                StatusPill(status = status)
                            }
                            if (status == ClothingStatus.READY_TO_STORE || status == ClothingStatus.IRONING) {
                                TextButton(onClick = { onBulkMove(listOf(item.id), ClothingStatus.AVAILABLE, "Returned clean") }) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Return to closet", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Laundry Batches History
            if (batches.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    SectionHeader(title = "Laundry Batches")
                }
                items(batches, key = { it.id }) { batch ->
                    val stage = ClothingStatus.fromRaw(batch.currentStage)
                    GlassSurfaceCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(batch.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${batch.itemCount} items · Started ${formatEpochMillisShort(batch.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(status = stage)
                            }
                            if (batch.careNote.isNotBlank()) {
                                Text(batch.careNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (batch.washedAtEpochMillis != null) {
                                    Text("Washed ${formatEpochMillisShort(batch.washedAtEpochMillis)}", style = MaterialTheme.typography.labelMedium, color = statusAccentColor(ClothingStatus.WASHING))
                                }
                                if (batch.driedAtEpochMillis != null) {
                                    Text("· Dried ${formatEpochMillisShort(batch.driedAtEpochMillis)}", style = MaterialTheme.typography.labelMedium, color = statusAccentColor(ClothingStatus.DRYING))
                                }
                                if (batch.ironedAtEpochMillis != null) {
                                    Text("· Ironed ${formatEpochMillisShort(batch.ironedAtEpochMillis)}", style = MaterialTheme.typography.labelMedium, color = statusAccentColor(ClothingStatus.IRONING))
                                }
                            }
                            if (stage != ClothingStatus.AVAILABLE) {
                                val nextStage = when (stage) {
                                    ClothingStatus.LAUNDRY_BASKET -> ClothingStatus.WASHING
                                    ClothingStatus.WASHING -> ClothingStatus.DRYING
                                    ClothingStatus.DRYING -> ClothingStatus.IRONING
                                    ClothingStatus.IRONING -> ClothingStatus.READY_TO_STORE
                                    else -> ClothingStatus.AVAILABLE
                                }
                                OutlinedButton(
                                    onClick = { onAdvanceBatch(batch, nextStage) },
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text("Mark Batch ${nextStage.label}")
                                }
                            }
                        }
                    }
                }
            }

            // Care instruction presets reference
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Care Reference")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(carePresets, key = { it.id }) { care ->
                        GlassSurfaceCard(modifier = Modifier.width(210.dp)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.DryCleaning, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(care.title, style = MaterialTheme.typography.labelLarge)
                                }
                                Text(care.washMode, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(care.dryMode, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(care.ironMode, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBatchDialog) {
        var batchName by remember { mutableStateOf("Load ${batches.size + 1}") }
        var careNote by remember { mutableStateOf("Cold gentle wash") }
        AlertDialog(
            onDismissRequest = { showBatchDialog = false },
            title = { Text("Create Laundry Batch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${selectedIds.size} selected item(s) will move to Washing.")
                    OutlinedTextField(
                        value = batchName,
                        onValueChange = { batchName = it },
                        label = { Text("Batch name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = careNote,
                        onValueChange = { careNote = it },
                        label = { Text("Care instructions") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateBatch(batchName, selectedIds.toList(), careNote, ClothingStatus.WASHING)
                        selectedIds = emptySet()
                        showBatchDialog = false
                    },
                ) { Text("Start Washing") }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDialog = false }) { Text("Cancel") }
            },
        )
    }
}
