package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ClothingItemEntity
import com.example.data.model.ClothingStatus
import com.example.data.model.SmartOutfitSuggestion
import com.example.ui.AiUiState
import com.example.ui.StylistMessage
import com.example.ui.components.GarmentThumbnail
import com.example.ui.components.GlassSurfaceCard

@Composable
fun AiStylistScreen(
    allItems: List<ClothingItemEntity>,
    messages: List<StylistMessage>,
    stylistState: AiUiState<Unit>,
    onSendPrompt: (String) -> Unit,
    onFeedback: (SmartOutfitSuggestion, Boolean) -> Unit,
    onUseSuggestionInStudio: (List<String>) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    var input by remember { mutableStateOf("") }
    val availableCount = remember(allItems) {
        allItems.count { !it.isArchived && ClothingStatus.fromRaw(it.status).isAvailableForWear }
    }

    val quickPrompts = listOf(
        "What should I wear today?",
        "Suggest three combinations using my available clothes.",
        "Suggest an outfit for a formal event.",
        "Suggest something I haven't worn recently.",
        "Which trousers match a crisp shirt?",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("stylist_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Gemini AI Stylist", style = MaterialTheme.typography.titleLarge)
                Text(
                    "$availableCount clean, unreserved items available for suggestions",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Quick prompt chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = { onSendPrompt(prompt) },
                    label = { Text(prompt) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    GlassSurfaceCard {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text("Personal Styling, Grounded in Reality", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Ask a question above. Gemini only recommends clothes currently marked Available and not reserved for today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                if (msg.isUser) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        GlassSurfaceCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(0.84f),
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        msg.suggestions.forEach { s ->
                            val previewItems = s.itemIds.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
                            GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                                    Text(s.occasion, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(s.reasoning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(previewItems, key = { it.id }) { g ->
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row {
                                            IconButton(onClick = { onFeedback(s, true) }) {
                                                Icon(Icons.Outlined.ThumbUp, contentDescription = "Like recommendation")
                                            }
                                            IconButton(onClick = { onFeedback(s, false) }) {
                                                Icon(Icons.Outlined.ThumbDown, contentDescription = "Reject recommendation")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onUseSuggestionInStudio(s.itemIds) },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Open in Studio")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (stylistState is AiUiState.Loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stylistState.status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (stylistState is AiUiState.Error) {
                item {
                    GlassSurfaceCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(
                            text = stylistState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }

        // Composer bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask your AI Stylist...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("stylist_input"),
            )
            Button(
                onClick = {
                    val q = input.trim()
                    if (q.isNotBlank()) {
                        onSendPrompt(q)
                        input = ""
                    }
                },
                enabled = stylistState !is AiUiState.Loading && input.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.testTag("stylist_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send prompt", modifier = Modifier.size(18.dp))
            }
        }
    }
}
