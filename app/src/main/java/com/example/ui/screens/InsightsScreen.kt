package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ClothingItemEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.WearLogEntity
import com.example.data.model.CategoryGroup
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.SectionHeader
import java.util.Locale

@Composable
fun InsightsScreen(
    allItems: List<ClothingItemEntity>,
    outfits: List<OutfitEntity>,
    wearLogs: List<WearLogEntity>,
    onOpenItemDetail: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    var unwornWindowDays by remember { mutableIntStateOf(30) }

    val activeItems = remember(allItems) { allItems.filter { !it.isArchived } }
    val byGroup = remember(activeItems) {
        CategoryGroup.entries.map { group ->
            group.label to activeItems.filter { it.categoryGroup == group.name }.sumOf { it.quantity.coerceAtLeast(1) }
        }
    }
    val mostWorn = remember(activeItems) { activeItems.sortedByDescending { it.wearCount }.take(5) }
    val leastWorn = remember(activeItems) { activeItems.sortedBy { it.wearCount }.take(5) }
    val favoriteCombos = remember(outfits) { outfits.filter { it.isFavorite || it.wearCount > 0 }.sortedByDescending { it.wearCount }.take(4) }
    val totalSpend = remember(activeItems) { activeItems.mapNotNull { it.price }.sum() }
    val totalWears = remember(activeItems) { activeItems.sumOf { it.wearCount } }
    val totalLaundry = remember(activeItems) { activeItems.sumOf { it.laundryCount } }
    val unwornItems = remember(activeItems, unwornWindowDays) {
        val cutoff = System.currentTimeMillis() - (unwornWindowDays.toLong() * 86_400_000L)
        activeItems.filter { (it.lastWornEpochMillis ?: it.createdAt) < cutoff }
    }
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("insights_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Insights & Analytics", style = MaterialTheme.typography.titleLarge)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Summary Row
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassSurfaceCard(modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Expenditure", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(String.format(Locale.getDefault(), "%.0f", totalSpend), style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                    GlassSurfaceCard(modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Total Wears", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(totalWears.toString(), style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                    GlassSurfaceCard(modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Laundry", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(totalLaundry.toString(), style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }
            }

            // Native Compose Canvas Category Chart
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Inventory by Category", style = MaterialTheme.typography.titleMedium)
                        val maxCount = (byGroup.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                        byGroup.forEach { (label, count) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodySmall)
                                    Text("$count", style = MaterialTheme.typography.labelLarge)
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                ) {
                                    drawRoundRect(
                                        color = trackColor,
                                        topLeft = Offset.Zero,
                                        size = size,
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                    )
                                    val fraction = count.toFloat() / maxCount.toFloat()
                                    if (fraction > 0f) {
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset.Zero,
                                            size = Size(size.width * fraction, size.height),
                                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Most Worn & Cost Per Wear
            item {
                SectionHeader(title = "Most Worn & Cost per Wear")
                Spacer(Modifier.height(8.dp))
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (mostWorn.isEmpty()) {
                            Text("Add garments and record wears to populate analytics.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            mostWorn.forEach { item ->
                                val cpw = if (item.price != null && item.wearCount > 0) {
                                    " · ${String.format(Locale.getDefault(), "%.2f", item.price / item.wearCount)}/wear"
                                } else ""
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text("${item.wearCount}×$cpw", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // Unworn 30 / 60 / 90 days
            item {
                SectionHeader(title = "Unworn Rotation Check")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90).forEach { days ->
                        FilterChip(
                            selected = unwornWindowDays == days,
                            onClick = { unwornWindowDays = days },
                            label = { Text("${days}d+") },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (unwornItems.isEmpty()) {
                            Text("No garments idle for $unwornWindowDays+ days.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            unwornItems.take(8).forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${item.subcategory}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Least worn
            if (leastWorn.isNotEmpty()) {
                item {
                    SectionHeader(title = "Least Worn")
                    Spacer(Modifier.height(8.dp))
                    GlassSurfaceCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            leastWorn.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${item.wearCount} wears", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Favorite combinations
            if (favoriteCombos.isNotEmpty()) {
                item {
                    SectionHeader(title = "Top Combinations")
                    Spacer(Modifier.height(8.dp))
                    GlassSurfaceCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            favoriteCombos.forEach { o ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(o.name, style = MaterialTheme.typography.bodyMedium)
                                    Text("${o.wearCount}×", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
