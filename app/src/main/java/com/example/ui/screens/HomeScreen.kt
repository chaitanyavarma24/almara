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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CalendarEventEntity
import com.example.data.local.ClothingItemEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.OutfitReservationEntity
import com.example.data.model.SmartOutfitSuggestion
import com.example.data.repository.formatEpochDayShort
import com.example.data.repository.formatEpochMillisShort
import com.example.ui.DashboardMetrics
import com.example.ui.components.BundledHeroArt
import com.example.ui.components.GarmentThumbnail
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalWardrobeColors
import java.time.LocalDate

@Composable
fun HomeScreen(
    metrics: DashboardMetrics,
    allItems: List<ClothingItemEntity>,
    outfits: List<OutfitEntity>,
    events: List<CalendarEventEntity>,
    reservations: List<OutfitReservationEntity>,
    suggestions: List<SmartOutfitSuggestion>,
    hasSampleData: Boolean,
    onOpenAddItem: (initialMode: Int) -> Unit,
    onOpenItemDetail: (String) -> Unit,
    onNavigateOutfits: () -> Unit,
    onNavigateLaundry: () -> Unit,
    onNavigateCalendar: () -> Unit,
    onNavigateCloset: () -> Unit,
    onOpenAiStylist: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenSettings: () -> Unit,
    onUseSuggestion: (List<String>) -> Unit,
    onLoadSampleData: () -> Unit,
) {
    val today = LocalDate.now().toEpochDay()
    val todayReservation = reservations.firstOrNull { it.dateEpochDay == today }
    val todayOutfit = todayReservation?.primaryOutfitId?.let { id ->
        outfits.firstOrNull { it.id == id }
    }
    val upcomingEvents = events.filter { it.dateEpochDay >= today }.take(4)
    val recentlyWorn = allItems
        .filter { it.lastWornEpochMillis != null && !it.isArchived }
        .sortedByDescending { it.lastWornEpochMillis }
        .take(8)
    val ext = LocalWardrobeColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.brand_wordmark),
                        style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.6.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (metrics.totalItems == 0) {
                            "Personal wardrobe lifecycle system"
                        } else if (hasSampleData) {
                            "${metrics.availableItems} clean & ready · Sample data"
                        } else {
                            "${metrics.availableItems} clean & ready today"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasSampleData) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onOpenInsights,
                        modifier = Modifier.testTag("home_insights_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Analytics,
                            contentDescription = "Insights",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Empty-Closet Hero & Quick-Add Wizard (per user choice: empty start + quick add wizard)
        if (metrics.totalItems == 0) {
            item {
                GlassSurfaceCard(cornerRadius = 24.dp) {
                    Column {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            BundledHeroArt(
                                drawableRes = R.drawable.img_empty_closet_hero,
                                contentDescription = "Minimalist obsidian wardrobe rail",
                                aspectRatio = 16f / 9f,
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                                            ),
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(18.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_closet_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.empty_closet_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "QUICK-ADD WIZARD",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                WizardTile(
                                    title = "Take Photo",
                                    subtitle = "Camera + AI tag",
                                    icon = Icons.Outlined.AddAPhoto,
                                    onClick = { onOpenAddItem(0) },
                                    modifier = Modifier.weight(1f).testTag("wizard_camera"),
                                )
                                WizardTile(
                                    title = "Gallery",
                                    subtitle = "Multi-select",
                                    icon = Icons.Outlined.PhotoLibrary,
                                    onClick = { onOpenAddItem(1) },
                                    modifier = Modifier.weight(1f).testTag("wizard_gallery"),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                WizardTile(
                                    title = "Paste URL",
                                    subtitle = "Image or store",
                                    icon = Icons.Outlined.Link,
                                    onClick = { onOpenAddItem(2) },
                                    modifier = Modifier.weight(1f).testTag("wizard_url"),
                                )
                                WizardTile(
                                    title = "Manual",
                                    subtitle = "No photo needed",
                                    icon = Icons.Outlined.EditNote,
                                    onClick = { onOpenAddItem(3) },
                                    modifier = Modifier.weight(1f).testTag("wizard_manual"),
                                )
                            }
                            OutlinedButton(
                                onClick = onLoadSampleData,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("home_load_sample_button"),
                            ) {
                                Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Load Sample Wardrobe to Test 3D Rack")
                            }
                        }
                    }
                }
            }
        } else {
            // 3D Scrolling Closet Rack Spotlight Card
            item {
                GlassSurfaceCard(
                    onClick = onNavigateCloset,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    cornerRadius = 22.dp,
                    modifier = Modifier.testTag("home_open_3d_rack_card"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ViewCarousel,
                                contentDescription = "3D Closet Rack",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "3D Closet Rack",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Swipe garments on a 3D rail & tap to flip spec tags.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = "Open 3D Rack",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Live KPI Grid (always driven by real Room data)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricTile(
                        label = "Total Items",
                        value = metrics.totalItems.toString(),
                        accent = MaterialTheme.colorScheme.onBackground,
                        onClick = onNavigateCloset,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Available",
                        value = metrics.availableItems.toString(),
                        accent = ext.statusAvailable,
                        onClick = onNavigateCloset,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricTile(
                        label = "In Laundry",
                        value = metrics.inLaundryItems.toString(),
                        accent = ext.statusWashing,
                        onClick = onNavigateLaundry,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Reserved",
                        value = metrics.reservedItems.toString(),
                        accent = ext.statusReserved,
                        onClick = onNavigateCalendar,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Quick Actions Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionPill(
                    icon = Icons.Rounded.Add,
                    label = "Add",
                    onClick = { onOpenAddItem(0) },
                    primary = true,
                    modifier = Modifier.weight(1f).testTag("quick_add_button"),
                )
                QuickActionPill(
                    icon = Icons.Outlined.Style,
                    label = "Outfit",
                    onClick = onNavigateOutfits,
                    modifier = Modifier.weight(1f).testTag("quick_outfit_button"),
                )
                QuickActionPill(
                    icon = Icons.Outlined.LocalLaundryService,
                    label = "Laundry",
                    onClick = onNavigateLaundry,
                    modifier = Modifier.weight(1f).testTag("quick_laundry_button"),
                )
                QuickActionPill(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "Stylist",
                    onClick = onOpenAiStylist,
                    modifier = Modifier.weight(1f).testTag("quick_stylist_button"),
                )
            }
        }

        // Today's Planned Outfit
        item {
            SectionHeader(
                title = "Today's Plan",
                trailingActionLabel = if (todayOutfit == null) "Plan" else "Calendar",
                onTrailingClick = onNavigateCalendar,
            )
            Spacer(Modifier.height(10.dp))
            GlassSurfaceCard(onClick = onNavigateCalendar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checkroom,
                            contentDescription = "Today's planned outfit",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = todayOutfit?.name ?: "No outfit planned yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = todayOutfit?.let { "${it.occasion} · Reserved for today" }
                                ?: "Tap to reserve a clean outfit for today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // AI Stylist Banner
        item {
            GlassSurfaceCard(
                onClick = onOpenAiStylist,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Gemini AI Stylist",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gemini AI Stylist",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Ask what to wear using only clean, unreserved items.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onOpenAiStylist,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("open_ai_stylist_cta"),
                    ) {
                        Text("Ask", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Smart Outfit Recommendations
        if (suggestions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Ready-to-Wear Picks",
                    trailingActionLabel = "Studio",
                    onTrailingClick = onNavigateOutfits,
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(suggestions, key = { it.id }) { suggestion ->
                        val previewItems = suggestion.itemIds.mapNotNull { id ->
                            allItems.firstOrNull { it.id == id }
                        }
                        GlassSurfaceCard(
                            onClick = { onUseSuggestion(suggestion.itemIds) },
                            modifier = Modifier.width(248.dp),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    previewItems.take(3).forEach { garment ->
                                        GarmentThumbnail(
                                            imagePath = garment.imagePath,
                                            categoryGroup = garment.categoryGroup,
                                            colorName = garment.color,
                                            contentDescription = garment.name,
                                            modifier = Modifier.size(56.dp),
                                            cornerRadius = 10.dp,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = suggestion.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${suggestion.occasion} · ${suggestion.score}% match",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = suggestion.reasoning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Worn
        if (recentlyWorn.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently Worn",
                    trailingActionLabel = "All",
                    onTrailingClick = onNavigateCloset,
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentlyWorn, key = { it.id }) { item ->
                        Column(
                            modifier = Modifier
                                .width(102.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenItemDetail(item.id) }
                                .padding(bottom = 4.dp),
                        ) {
                            GarmentThumbnail(
                                imagePath = item.imagePath,
                                categoryGroup = item.categoryGroup,
                                colorName = item.color,
                                contentDescription = item.name,
                                modifier = Modifier.size(102.dp),
                                cornerRadius = 14.dp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatEpochMillisShort(item.lastWornEpochMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Events
        if (upcomingEvents.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Upcoming Events",
                    trailingActionLabel = "Calendar",
                    onTrailingClick = onNavigateCalendar,
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    upcomingEvents.forEach { event ->
                        GlassSurfaceCard(onClick = onNavigateCalendar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(event.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = buildString {
                                            append(formatEpochDayShort(event.dateEpochDay))
                                            if (event.timeLabel.isNotBlank()) append(" · ").append(event.timeLabel)
                                            append(" · ").append(event.occasion)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurfaceCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
            )
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val bg = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bg,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun WizardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
