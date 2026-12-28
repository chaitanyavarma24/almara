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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.ClothingItemEntity
import com.example.data.model.CategoryGroup
import com.example.data.model.ClothingStatus
import com.example.data.model.WardrobeColorPalette
import com.example.ui.ClosetSort
import com.example.ui.components.Closet3DRackView
import com.example.ui.components.GarmentGridCard
import com.example.ui.components.GarmentListRow
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.LocalWardrobeColors

enum class ClosetViewMode(val label: String) {
    RACK_3D("3D Rack"),
    GRID("Grid"),
    LIST("List"),
}

@Composable
fun ClosetScreen(
    items: List<ClothingItemEntity>,
    categories: List<CategoryEntity>,
    hasSampleData: Boolean,
    onOpenItemDetail: (String) -> Unit,
    onToggleFavorite: (ClothingItemEntity) -> Unit,
    onMarkWorn: (ClothingItemEntity) -> Unit,
    onSendToLaundry: (ClothingItemEntity) -> Unit,
    onOpenAddItem: (Int) -> Unit,
    onLoadSampleData: () -> Unit,
    onClearSampleData: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var selectedSubcategory by remember { mutableStateOf<String?>(null) }
    var selectedColor by remember { mutableStateOf<String?>(null) }
    var onlyAvailable by remember { mutableStateOf(false) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf(ClosetViewMode.RACK_3D) }
    var sort by remember { mutableStateOf(ClosetSort.RECENTLY_ADDED) }
    var sortExpanded by remember { mutableStateOf(false) }

    val availableSubcategories by remember(categories, selectedGroup) {
        derivedStateOf {
            if (selectedGroup == null) emptyList()
            else categories.filter { it.groupName == selectedGroup }.map { it.subcategoryName }.distinct()
        }
    }

    val filteredItems by remember(
        items,
        searchQuery,
        selectedGroup,
        selectedSubcategory,
        selectedColor,
        onlyAvailable,
        onlyFavorites,
        sort,
    ) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val list = items.filter { item ->
                if (item.isArchived && selectedGroup != "ARCHIVED") return@filter false
                val matchesSearch = q.isEmpty() ||
                    item.name.lowercase().contains(q) ||
                    item.brand.lowercase().contains(q) ||
                    item.subcategory.lowercase().contains(q) ||
                    item.color.lowercase().contains(q) ||
                    item.notes.lowercase().contains(q)
                val matchesGroup = selectedGroup == null ||
                    (selectedGroup == "ARCHIVED" && item.isArchived) ||
                    item.categoryGroup == selectedGroup
                val matchesSub = selectedSubcategory == null || item.subcategory == selectedSubcategory
                val matchesColor = selectedColor == null ||
                    item.color.lowercase().contains(selectedColor!!.lowercase())
                val matchesAvail = !onlyAvailable || ClothingStatus.fromRaw(item.status).isAvailableForWear
                val matchesFav = !onlyFavorites || item.isFavorite
                matchesSearch && matchesGroup && matchesSub && matchesColor && matchesAvail && matchesFav
            }
            when (sort) {
                ClosetSort.RECENTLY_ADDED -> list.sortedByDescending { it.createdAt }
                ClosetSort.RECENTLY_WORN -> list.sortedByDescending { it.lastWornEpochMillis ?: 0L }
                ClosetSort.MOST_WORN -> list.sortedByDescending { it.wearCount }
                ClosetSort.NAME -> list.sortedBy { it.name.lowercase() }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Digital Closet",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${filteredItems.size} garment${if (filteredItems.size == 1) "" else "s"} shown",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { sortExpanded = true }, modifier = Modifier.testTag("closet_sort_button")) {
                        Icon(Icons.Outlined.Sort, contentDescription = "Sort closet")
                    }
                    DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                        ClosetSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    sort = option
                                    sortExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // 3-Mode View Switcher (3D Rack / Grid / List)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClosetViewMode.entries.forEach { mode ->
                val selected = viewMode == mode
                val modeIcon = when (mode) {
                    ClosetViewMode.RACK_3D -> Icons.Outlined.ViewCarousel
                    ClosetViewMode.GRID -> Icons.Outlined.GridView
                    ClosetViewMode.LIST -> Icons.Outlined.ViewList
                }
                FilterChip(
                    selected = selected,
                    onClick = { viewMode = mode },
                    label = { Text(mode.label, maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("closet_mode_${mode.name.lowercase()}"),
                )
            }
        }

        // Sample Data Banner
        if (hasSampleData) {
            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Sample test wardrobe active",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    TextButton(
                        onClick = onClearSampleData,
                        modifier = Modifier.testTag("closet_clear_sample_button"),
                    ) {
                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        } else {
            Spacer(Modifier.height(6.dp))
        }

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search name, brand, color, category...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = LocalWardrobeColors.current.hairlineBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("closet_search_input"),
        )

        Spacer(Modifier.height(10.dp))

        // Category group chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = selectedGroup == null,
                    onClick = {
                        selectedGroup = null
                        selectedSubcategory = null
                    },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            items(CategoryGroup.entries) { group ->
                FilterChip(
                    selected = selectedGroup == group.name,
                    onClick = {
                        selectedGroup = if (selectedGroup == group.name) null else group.name
                        selectedSubcategory = null
                    },
                    label = { Text(group.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = onlyAvailable,
                    onClick = { onlyAvailable = !onlyAvailable },
                    label = { Text("Available") },
                )
            }
            item {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = { Text("Favorites") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
            item {
                FilterChip(
                    selected = selectedGroup == "ARCHIVED",
                    onClick = {
                        selectedGroup = if (selectedGroup == "ARCHIVED") null else "ARCHIVED"
                        selectedSubcategory = null
                    },
                    label = { Text("Archived") },
                )
            }
        }

        // Subcategory drill-down chips
        if (availableSubcategories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(availableSubcategories) { sub ->
                    FilterChip(
                        selected = selectedSubcategory == sub,
                        onClick = { selectedSubcategory = if (selectedSubcategory == sub) null else sub },
                        label = { Text(sub) },
                    )
                }
            }
        }

        // Compact color filter row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(WardrobeColorPalette.swatches) { swatch ->
                val isSelected = selectedColor == swatch.name
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        )
                        .clickable {
                            selectedColor = if (isSelected) null else swatch.name
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.hex)),
                        )
                        Text(
                            text = swatch.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checkroom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (items.isEmpty()) "Your closet is empty" else "No matching garments",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (items.isEmpty()) {
                                "Add shirts, trousers, shoes, or private essentials without a photo."
                            } else {
                                "Try clearing your search or active filters."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { onOpenAddItem(0) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("closet_empty_add_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Garment")
                        }
                        if (items.isEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onLoadSampleData,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("closet_empty_load_sample_button"),
                            ) {
                                Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Load Sample Wardrobe")
                            }
                        }
                    }
                }
            }
        } else {
            when (viewMode) {
                ClosetViewMode.RACK_3D -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 4.dp, bottom = 96.dp),
                    ) {
                        Closet3DRackView(
                            items = filteredItems,
                            onOpenItemDetail = onOpenItemDetail,
                            onToggleFavorite = onToggleFavorite,
                            onMarkWorn = onMarkWorn,
                            onSendToLaundry = onSendToLaundry,
                        )
                    }
                }

                ClosetViewMode.GRID -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val rows = filteredItems.chunked(2)
                        items(rows) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                rowItems.forEach { garment ->
                                    GarmentGridCard(
                                        item = garment,
                                        onClick = { onOpenItemDetail(garment.id) },
                                        onToggleFavorite = { onToggleFavorite(garment) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                ClosetViewMode.LIST -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filteredItems, key = { it.id }) { garment ->
                            GarmentListRow(
                                item = garment,
                                onClick = { onOpenItemDetail(garment.id) },
                                onToggleFavorite = { onToggleFavorite(garment) },
                            )
                        }
                    }
                }
            }
        }
    }
}
