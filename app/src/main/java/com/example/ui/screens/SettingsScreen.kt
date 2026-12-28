package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.cloud.SyncSummary
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutFromGoogle
import com.example.data.local.CategoryEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.CategoryGroup
import com.example.data.repository.formatEpochMillisShort
import com.example.ui.AiUiState
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: UserPreferencesEntity,
    categories: List<CategoryEntity>,
    syncState: AiUiState<SyncSummary>,
    hasSampleData: Boolean,
    onUpdatePreferences: ((UserPreferencesEntity) -> UserPreferencesEntity) -> Unit,
    onAddCustomCategory: (String, String, Boolean) -> Unit,
    onDeleteCustomCategory: (String) -> Unit,
    onSyncNow: () -> Unit,
    onLoadSampleData: () -> Unit,
    onClearSampleData: () -> Unit,
    onExportJson: suspend () -> String,
    onWipeAllData: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var newCategoryName by remember { mutableStateOf("") }
    var newCategoryGroup by remember { mutableStateOf(CategoryGroup.OTHER.name) }
    var newCategoryRequiresPhoto by remember { mutableStateOf(true) }
    var showWipeDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onUpdatePreferences { it.copy(notificationsEnabled = granted) }
    }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Profile & Settings", style = MaterialTheme.typography.titleLarge)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Optional Google Cloud Sync
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Optional Google Cloud Sync", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (currentUser != null) {
                                "Signed in as ${currentUser?.displayName ?: currentUser?.email ?: "Google User"}. " +
                                    "Last sync: ${formatEpochMillisShort(preferences.lastSyncedAtEpochMillis)}"
                            } else {
                                "Your wardrobe works fully offline in Room. Sign in with Google to sync clothing metadata, outfits, and wear logs to private Cloud Firestore."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (authError != null) {
                            Text(authError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (currentUser == null) {
                            Button(
                                onClick = {
                                    authBusy = true
                                    authError = null
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = {
                                            authBusy = false
                                            currentUser = Firebase.auth.currentUser
                                        },
                                        onAuthError = { msg ->
                                            authBusy = false
                                            authError = msg
                                        },
                                        onAuthCancelled = { authBusy = false },
                                    )
                                },
                                enabled = !authBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button"),
                            ) {
                                if (authBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Text("Sign in with Google")
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = syncState !is AiUiState.Loading,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("sync_now_button"),
                                ) {
                                    if (syncState is AiUiState.Loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync Now")
                                }
                                OutlinedButton(
                                    onClick = {
                                        signOutFromGoogle(credentialManager, scope) {
                                            currentUser = null
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Outlined.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.storage_not_provisioned_notice),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Theme Mode
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.themeMode == mode.name,
                                    onClick = { onUpdatePreferences { it.copy(themeMode = mode.name) } },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                    }
                }
            }

            // Notifications
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Local Reminders", style = MaterialTheme.typography.titleMedium)
                        ToggleRow(
                            label = "Enable reminders",
                            checked = preferences.notificationsEnabled,
                            onChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdatePreferences { it.copy(notificationsEnabled = enable) }
                                }
                            },
                        )
                        ToggleRow(
                            label = "Upcoming events & outfits",
                            checked = preferences.eventRemindersEnabled,
                            onChange = { v -> onUpdatePreferences { it.copy(eventRemindersEnabled = v) } },
                        )
                        ToggleRow(
                            label = "Laundry cycle reminders",
                            checked = preferences.laundryRemindersEnabled,
                            onChange = { v -> onUpdatePreferences { it.copy(laundryRemindersEnabled = v) } },
                        )
                        ToggleRow(
                            label = "Ironing queue reminders",
                            checked = preferences.ironingRemindersEnabled,
                            onChange = { v -> onUpdatePreferences { it.copy(ironingRemindersEnabled = v) } },
                        )
                    }
                }
            }

            // Custom Categories
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Custom Categories", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CategoryGroup.entries) { g ->
                                FilterChip(
                                    selected = newCategoryGroup == g.name,
                                    onClick = { newCategoryGroup = g.name },
                                    label = { Text(g.label) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text("New subcategory name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ToggleRow("Photo expected by default", newCategoryRequiresPhoto) {
                            newCategoryRequiresPhoto = it
                        }
                        Button(
                            onClick = {
                                if (newCategoryName.isNotBlank()) {
                                    onAddCustomCategory(newCategoryGroup, newCategoryName, newCategoryRequiresPhoto)
                                    newCategoryName = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("Add Category") }

                        val customCats = categories.filter { it.isCustom }
                        if (customCats.isNotEmpty()) {
                            customCats.forEach { c ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("${c.subcategoryName} (${c.groupName})", style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { onDeleteCustomCategory(c.id) }) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Test / Sample Data Controls
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Science,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text("Test / Sample Data", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (hasSampleData) {
                                "Sample garments, outfits, events, and a laundry batch are currently loaded for testing."
                            } else {
                                "Load 14 labeled sample garments across all categories to test the 3D closet rack, outfits, and laundry stages."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onLoadSampleData,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("settings_load_sample_button"),
                            ) {
                                Text("Load Sample", maxLines = 1)
                            }
                            if (hasSampleData) {
                                OutlinedButton(
                                    onClick = onClearSampleData,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("settings_clear_sample_button"),
                                ) {
                                    Text("Clear Sample", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Privacy: Export & Data Deletion
            item {
                GlassSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Privacy & Data", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val json = onExportJson()
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "WARDROBE OS Export")
                                        putExtra(Intent.EXTRA_TEXT, json)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Export Wardrobe JSON"))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("export_data_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export Wardrobe JSON")
                        }
                        OutlinedButton(
                            onClick = { showWipeDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("wipe_data_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete All Local Data", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text("Delete all local wardrobe data?") },
            text = { Text("This permanently removes all garments, photos, outfits, laundry batches, events, and wear logs from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeDialog = false
                        onWipeAllData()
                    },
                ) { Text("Delete Everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showWipeDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
