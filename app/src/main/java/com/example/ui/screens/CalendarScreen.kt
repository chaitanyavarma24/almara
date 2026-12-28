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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.CalendarEventEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.OutfitReservationEntity
import com.example.data.local.WearLogEntity
import com.example.data.repository.ReservationResult
import com.example.data.repository.formatEpochDayShort
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalWardrobeColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    events: List<CalendarEventEntity>,
    reservations: List<OutfitReservationEntity>,
    outfits: List<OutfitEntity>,
    wearLogs: List<WearLogEntity>,
    onCreateEvent: (String, Long, String, String, String, String?, String?, Boolean, (ReservationResult) -> Unit) -> Unit,
    onLogActualWorn: (OutfitReservationEntity, String?, List<String>, String) -> Unit,
    onDeleteEvent: (String, OutfitReservationEntity?) -> Unit,
) {
    var topTab by remember { mutableIntStateOf(0) } // 0 = Planner, 1 = Wear History
    var isWeeklyView by remember { mutableStateOf(false) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var historyRange by remember { mutableIntStateOf(2) } // 0 = Daily, 1 = Weekly, 2 = Monthly
    var actualLogReservation by remember { mutableStateOf<OutfitReservationEntity?>(null) }

    val selectedEpochDay = selectedDate.toEpochDay()
    val dayEvents by remember(events, selectedEpochDay) {
        derivedStateOf { events.filter { it.dateEpochDay == selectedEpochDay } }
    }
    val eventDaysSet by remember(events) {
        derivedStateOf { events.map { it.dateEpochDay }.toSet() }
    }
    val filteredWearLogs by remember(wearLogs, historyRange) {
        derivedStateOf {
            val today = LocalDate.now().toEpochDay()
            when (historyRange) {
                0 -> wearLogs.filter { it.dateEpochDay == today }
                1 -> wearLogs.filter { it.dateEpochDay >= today - 7 }
                else -> wearLogs.filter { it.dateEpochDay >= today - 31 }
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
                Text("Calendar", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Plan reservations & record actual wears",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("calendar_add_event_button"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Event")
            }
        }

        TabRow(selectedTabIndex = topTab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(
                selected = topTab == 0,
                onClick = { topTab = 0 },
                text = { Text("Planner") },
                icon = { Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
            Tab(
                selected = topTab == 1,
                onClick = { topTab = 1 },
                text = { Text("Wear History") },
                icon = { Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }

        if (topTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassSurfaceCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        if (isWeeklyView) selectedDate = selectedDate.minusWeeks(1)
                                        else visibleMonth = visibleMonth.minusMonths(1)
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
                                    }
                                    Text(
                                        text = "${visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${visibleMonth.year}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    IconButton(onClick = {
                                        if (isWeeklyView) selectedDate = selectedDate.plusWeeks(1)
                                        else visibleMonth = visibleMonth.plusMonths(1)
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                                    }
                                }
                                FilterChip(
                                    selected = isWeeklyView,
                                    onClick = { isWeeklyView = !isWeeklyView },
                                    label = { Text(if (isWeeklyView) "Week" else "Month") },
                                )
                            }

                            // Weekday headers
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                    Text(
                                        text = d,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LocalWardrobeColors.current.subtleText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            if (isWeeklyView) {
                                val monday = selectedDate.minusDays((selectedDate.dayOfWeek.value - 1).toLong())
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (offset in 0..6) {
                                        val date = monday.plusDays(offset.toLong())
                                        DayCell(
                                            date = date,
                                            isSelected = date == selectedDate,
                                            hasEvent = date.toEpochDay() in eventDaysSet,
                                            onClick = { selectedDate = date },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            } else {
                                val firstDay = visibleMonth.atDay(1)
                                val leadingBlanks = firstDay.dayOfWeek.value - 1
                                val totalDays = visibleMonth.lengthOfMonth()
                                val cells = List(leadingBlanks) { null } + (1..totalDays).map { visibleMonth.atDay(it) }
                                cells.chunked(7).forEach { week ->
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        for (col in 0..6) {
                                            val date = week.getOrNull(col)
                                            if (date == null) {
                                                Spacer(Modifier.weight(1f))
                                            } else {
                                                DayCell(
                                                    date = date,
                                                    isSelected = date == selectedDate,
                                                    hasEvent = date.toEpochDay() in eventDaysSet,
                                                    onClick = { selectedDate = date },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = formatEpochDayShort(selectedEpochDay),
                        trailingActionLabel = "Add Event",
                        onTrailingClick = { showCreateDialog = true },
                    )
                }

                if (dayEvents.isEmpty()) {
                    item {
                        GlassSurfaceCard {
                            Text(
                                text = "No events or outfit reservations scheduled for this day.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(dayEvents, key = { it.id }) { event ->
                        val res = reservations.firstOrNull { it.eventId == event.id }
                        val plannedOutfit = res?.primaryOutfitId?.let { id -> outfits.firstOrNull { it.id == id } }
                        val altOutfit = res?.alternativeOutfitId?.let { id -> outfits.firstOrNull { it.id == id } }
                        val actualOutfit = res?.actualOutfitId?.let { id -> outfits.firstOrNull { it.id == id } }
                        GlassSurfaceCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(event.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${event.occasion}${if (event.timeLabel.isNotBlank()) " · ${event.timeLabel}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteEvent(event.id, res) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete event", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                if (plannedOutfit != null) {
                                    Text("Planned: ${plannedOutfit.name}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                if (altOutfit != null) {
                                    Text("Alternative: ${altOutfit.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (actualOutfit != null) {
                                    Text("Actually Worn: ${actualOutfit.name}", style = MaterialTheme.typography.labelLarge, color = LocalWardrobeColors.current.statusAvailable)
                                } else if (res != null && res.status != "COMPLETED") {
                                    OutlinedButton(
                                        onClick = { actualLogReservation = res },
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Record Actual Outfit Worn")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Daily", "Weekly", "Monthly").forEachIndexed { idx, label ->
                            item {
                                FilterChip(
                                    selected = historyRange == idx,
                                    onClick = { historyRange = idx },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
                if (filteredWearLogs.isEmpty()) {
                    item {
                        GlassSurfaceCard {
                            Text(
                                text = "No wear history recorded for this period yet. Mark garments or outfits worn to build your permanent log.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(filteredWearLogs, key = { it.id }) { log ->
                        GlassSurfaceCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = log.outfitNameSnapshot?.takeIf { it.isNotBlank() } ?: "Individual Garments",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = formatEpochDayShort(log.dateEpochDay),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = log.itemNamesSnapshotCsv.replace("||", ", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (log.occasion.isNotBlank()) {
                                    Text(
                                        text = log.occasion,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LocalWardrobeColors.current.subtleText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var timeLabel by remember { mutableStateOf("09:00") }
        var occasion by remember { mutableStateOf("Work") }
        var notes by remember { mutableStateOf("") }
        var primaryOutfitId by remember { mutableStateOf<String?>(null) }
        var altOutfitId by remember { mutableStateOf<String?>(null) }
        var reminderEnabled by remember { mutableStateOf(true) }
        var conflictError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Event · ${formatEpochDayShort(selectedEpochDay)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event name *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = timeLabel, onValueChange = { timeLabel = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = occasion, onValueChange = { occasion = it }, label = { Text("Occasion") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (outfits.isNotEmpty()) {
                        Text("Reserve Primary Outfit", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(outfits) { o ->
                                FilterChip(
                                    selected = primaryOutfitId == o.id,
                                    onClick = { primaryOutfitId = if (primaryOutfitId == o.id) null else o.id },
                                    label = { Text(o.name) },
                                )
                            }
                        }
                        Text("Alternative Outfit (optional)", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(outfits) { o ->
                                FilterChip(
                                    selected = altOutfitId == o.id,
                                    onClick = { altOutfitId = if (altOutfitId == o.id) null else o.id },
                                    label = { Text(o.name) },
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Preparation reminder", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    }
                    if (conflictError != null) {
                        Text(conflictError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            conflictError = "Please enter an event name."
                            return@Button
                        }
                        onCreateEvent(
                            title,
                            selectedEpochDay,
                            timeLabel,
                            occasion,
                            notes,
                            primaryOutfitId,
                            altOutfitId,
                            reminderEnabled,
                        ) { res ->
                            when (res) {
                                is ReservationResult.Success -> showCreateDialog = false
                                is ReservationResult.Conflict -> conflictError =
                                    "Double-booking prevented: ${res.conflictingItemNames.joinToString(", ")} already reserved on this date."
                            }
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    actualLogReservation?.let { res ->
        AlertDialog(
            onDismissRequest = { actualLogReservation = null },
            title = { Text("Record Actual Outfit Worn") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Separate from the planned reservation, choose what you actually wore:")
                    if (res.primaryOutfitId != null) {
                        val name = outfits.firstOrNull { it.id == res.primaryOutfitId }?.name ?: "Planned Outfit"
                        Button(
                            onClick = {
                                onLogActualWorn(res, res.primaryOutfitId, emptyList(), "Planned Event")
                                actualLogReservation = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Wore Planned: $name") }
                    }
                    if (res.alternativeOutfitId != null) {
                        val name = outfits.firstOrNull { it.id == res.alternativeOutfitId }?.name ?: "Alternative Outfit"
                        OutlinedButton(
                            onClick = {
                                onLogActualWorn(res, res.alternativeOutfitId, emptyList(), "Event (Alternative)")
                                actualLogReservation = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Wore Alt: $name") }
                    }
                    outfits.filter { it.id != res.primaryOutfitId && it.id != res.alternativeOutfitId }.take(4).forEach { o ->
                        TextButton(
                            onClick = {
                                onLogActualWorn(res, o.id, emptyList(), o.occasion)
                                actualLogReservation = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Wore: ${o.name}") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { actualLogReservation = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isSelected: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isToday = date == LocalDate.now()
    Box(
        modifier = modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else -> androidx.compose.ui.graphics.Color.Transparent
                },
            )
            .border(
                width = if (isToday && !isSelected) 1.dp else 0.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (hasEvent) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        ),
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
