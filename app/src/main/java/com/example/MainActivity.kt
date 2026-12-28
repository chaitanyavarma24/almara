package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.di.AppContainer
import com.example.notifications.ReminderScheduler
import com.example.ui.WardrobeViewModel
import com.example.ui.navigation.BottomNavTab
import com.example.ui.navigation.WardrobeRoutes
import com.example.ui.screens.AddItemScreen
import com.example.ui.screens.AiStylistScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ClosetScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.LaundryScreen
import com.example.ui.screens.OutfitStudioScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WardrobeOsTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private val pendingSharedUrl = MutableStateFlow<String?>(null)
    private val pendingSharedImageUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)
        ReminderScheduler.ensureChannel(this)
        handleIncomingShareIntent(intent)
        enableEdgeToEdge()

        val container = AppContainer(applicationContext)
        val factory = WardrobeViewModel.Factory(
            repository = container.repository,
            mediaService = container.mediaStorageService,
            geminiAiService = container.geminiAiService,
            syncService = container.firestoreSyncService,
        )

        setContent {
            val vm: WardrobeViewModel = viewModel(factory = factory)
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val themeMode = ThemeMode.entries.firstOrNull { it.name == prefs.themeMode } ?: ThemeMode.DARK

            val incomingUrl by pendingSharedUrl.collectAsStateWithLifecycle()
            val incomingImage by pendingSharedImageUri.collectAsStateWithLifecycle()

            LaunchedEffect(incomingUrl, incomingImage) {
                if (!incomingUrl.isNullOrBlank() || incomingImage != null) {
                    vm.setSharedInput(incomingUrl, incomingImage)
                    pendingSharedUrl.value = null
                    pendingSharedImageUri.value = null
                }
            }

            WardrobeOsTheme(themeMode = themeMode) {
                WardrobeOsApp(viewModel = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val type = intent.type.orEmpty()
        if (type.startsWith("text/")) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            val urlMatch = Regex("""https://\S+""").find(sharedText)?.value
            if (!urlMatch.isNullOrBlank()) {
                pendingSharedUrl.value = urlMatch
            }
        } else if (type.startsWith("image/")) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (uri != null) {
                pendingSharedImageUri.value = uri
            }
        }
    }
}

@Composable
private fun WardrobeOsApp(viewModel: WardrobeViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allItems by viewModel.allItems.collectAsStateWithLifecycle()
    val hasSampleData by viewModel.hasSampleData.collectAsStateWithLifecycle()
    val outfits by viewModel.outfits.collectAsStateWithLifecycle()
    val outfitItems by viewModel.outfitItems.collectAsStateWithLifecycle()
    val wearLogs by viewModel.wearLogs.collectAsStateWithLifecycle()
    val laundryBatches by viewModel.laundryBatches.collectAsStateWithLifecycle()
    val events by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val reservations by viewModel.reservations.collectAsStateWithLifecycle()
    val carePresets by viewModel.careInstructions.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val suggestions by viewModel.smartSuggestions.collectAsStateWithLifecycle()
    val prefilledOutfitIds by viewModel.preselectedOutfitItemIds.collectAsStateWithLifecycle()
    val editingDraft by viewModel.editingDraft.collectAsStateWithLifecycle()
    val sharedUrl by viewModel.sharedDraftUrl.collectAsStateWithLifecycle()
    val sharedImage by viewModel.sharedDraftImageUri.collectAsStateWithLifecycle()
    val urlImportState by viewModel.urlImportState.collectAsStateWithLifecycle()
    val isImportingUrl by viewModel.isImportingUrl.collectAsStateWithLifecycle()
    val garmentAiState by viewModel.garmentAiState.collectAsStateWithLifecycle()
    val stylistMessages by viewModel.stylistMessages.collectAsStateWithLifecycle()
    val stylistState by viewModel.stylistState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    var addInitialMode by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Automatically open Add screen when Android Share target delivers a URL or photo
    LaunchedEffect(sharedUrl, sharedImage) {
        if (!sharedUrl.isNullOrBlank() || sharedImage != null) {
            navController.navigate(WardrobeRoutes.ADD_ITEM) {
                launchSingleTop = true
            }
        }
    }

    val isTopLevelRoute = BottomNavTab.entries.any { it.route == currentRoute }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == BottomNavTab.CLOSET.route) {
                    FloatingActionButton(
                        onClick = {
                            viewModel.clearEditingDraft()
                            addInitialMode = 0
                            navController.navigate(WardrobeRoutes.ADD_ITEM)
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("closet_fab_add"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add garment")
                    }
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(BottomNavTab.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevelRoute && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        BottomNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(BottomNavTab.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = BottomNavTab.HOME.route,
                    ) {
                        composable(BottomNavTab.HOME.route) {
                            HomeScreen(
                                metrics = metrics,
                                allItems = allItems,
                                outfits = outfits,
                                events = events,
                                reservations = reservations,
                                suggestions = suggestions,
                                hasSampleData = hasSampleData,
                                onOpenAddItem = { mode ->
                                    viewModel.clearEditingDraft()
                                    addInitialMode = mode
                                    navController.navigate(WardrobeRoutes.ADD_ITEM)
                                },
                                onOpenItemDetail = { id ->
                                    navController.navigate("${WardrobeRoutes.ITEM_DETAIL}/$id")
                                },
                                onNavigateOutfits = { navController.navigate(BottomNavTab.OUTFITS.route) },
                                onNavigateLaundry = { navController.navigate(BottomNavTab.LAUNDRY.route) },
                                onNavigateCalendar = { navController.navigate(BottomNavTab.CALENDAR.route) },
                                onNavigateCloset = { navController.navigate(BottomNavTab.CLOSET.route) },
                                onOpenAiStylist = { navController.navigate(WardrobeRoutes.AI_STYLIST) },
                                onOpenInsights = { navController.navigate(WardrobeRoutes.INSIGHTS) },
                                onOpenSettings = { navController.navigate(WardrobeRoutes.SETTINGS) },
                                onUseSuggestion = { ids ->
                                    viewModel.prefillOutfitBuilder(ids)
                                    navController.navigate(BottomNavTab.OUTFITS.route)
                                },
                                onLoadSampleData = { viewModel.loadSampleData() },
                            )
                        }

                        composable(BottomNavTab.CLOSET.route) {
                            ClosetScreen(
                                items = allItems,
                                categories = categories,
                                hasSampleData = hasSampleData,
                                onOpenItemDetail = { id ->
                                    navController.navigate("${WardrobeRoutes.ITEM_DETAIL}/$id")
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onMarkWorn = { item -> viewModel.markItemsWorn(listOf(item.id)) },
                                onSendToLaundry = { item ->
                                    viewModel.changeItemStatus(
                                        item.id,
                                        com.example.data.model.ClothingStatus.LAUNDRY_BASKET,
                                        "Sent from 3D rack",
                                    )
                                },
                                onOpenAddItem = { mode ->
                                    viewModel.clearEditingDraft()
                                    addInitialMode = mode
                                    navController.navigate(WardrobeRoutes.ADD_ITEM)
                                },
                                onLoadSampleData = { viewModel.loadSampleData() },
                                onClearSampleData = { viewModel.clearSampleData() },
                            )
                        }

                        composable(BottomNavTab.OUTFITS.route) {
                            OutfitStudioScreen(
                                allItems = allItems,
                                outfits = outfits,
                                outfitItems = outfitItems,
                                suggestions = suggestions,
                                prefilledItemIds = prefilledOutfitIds,
                                onConsumePrefill = { viewModel.consumePrefilledOutfitItems() },
                                onSaveOutfit = { id, name, occ, form, tags, fav, notes, itemIds ->
                                    viewModel.saveOutfit(id, name, occ, form, tags, fav, notes, itemIds)
                                },
                                onDuplicateOutfit = { viewModel.duplicateOutfit(it) },
                                onToggleFavorite = { viewModel.toggleOutfitFavorite(it) },
                                onDeleteOutfit = { viewModel.deleteOutfit(it) },
                                onWearOutfit = { outfit, ids ->
                                    viewModel.markItemsWorn(ids, outfit.id, outfit.name, outfit.occasion)
                                },
                                onOpenAiStylist = { navController.navigate(WardrobeRoutes.AI_STYLIST) },
                            )
                        }

                        composable(BottomNavTab.LAUNDRY.route) {
                            LaundryScreen(
                                allItems = allItems,
                                batches = laundryBatches,
                                carePresets = carePresets,
                                onBulkMove = { ids, status, note ->
                                    viewModel.bulkMoveStatus(ids, status, note)
                                },
                                onCreateBatch = { label, ids, note, stage ->
                                    viewModel.createLaundryBatch(label, ids, note, stage)
                                },
                                onAdvanceBatch = { batch, nextStage ->
                                    viewModel.advanceBatch(batch, nextStage)
                                },
                                onOpenItemDetail = { id ->
                                    navController.navigate("${WardrobeRoutes.ITEM_DETAIL}/$id")
                                },
                            )
                        }

                        composable(BottomNavTab.CALENDAR.route) {
                            val context = androidx.compose.ui.platform.LocalContext.current
                            CalendarScreen(
                                events = events,
                                reservations = reservations,
                                outfits = outfits,
                                wearLogs = wearLogs,
                                onCreateEvent = { title, epochDay, timeLabel, occ, notes, primaryId, altId, reminder, onRes ->
                                    viewModel.createEventAndReservation(
                                        title, epochDay, timeLabel, occ, notes, primaryId, altId, reminder,
                                    ) { result ->
                                        if (result is com.example.data.repository.ReservationResult.Success &&
                                            reminder && preferences.notificationsEnabled && preferences.eventRemindersEnabled
                                        ) {
                                            val trigger = LocalDate.ofEpochDay(epochDay)
                                                .atTime(8, 0)
                                                .atZone(ZoneId.systemDefault())
                                                .toInstant()
                                                .toEpochMilli()
                                            ReminderScheduler.scheduleReminder(
                                                context = context,
                                                requestCode = result.reservationId.hashCode(),
                                                triggerAtMillis = trigger,
                                                title = "Outfit Ready: $title",
                                                body = "Review your planned outfit reservation for $occ.",
                                            )
                                        }
                                        onRes(result)
                                    }
                                },
                                onLogActualWorn = { res, actualOutfitId, actualIds, occ ->
                                    viewModel.logActualOutfitWorn(res, actualOutfitId, actualIds, occ)
                                },
                                onDeleteEvent = { eventId, res ->
                                    viewModel.deleteEvent(eventId, res)
                                },
                            )
                        }

                        composable(WardrobeRoutes.ADD_ITEM) {
                            AddItemScreen(
                                categories = categories,
                                mediaService = viewModel.mediaService,
                                editingDraft = editingDraft,
                                sharedUrl = sharedUrl,
                                sharedImageUri = sharedImage,
                                initialMode = addInitialMode,
                                urlImportState = urlImportState,
                                isImportingUrl = isImportingUrl,
                                garmentAiState = garmentAiState,
                                onImportUrl = { viewModel.importFromUrl(it) },
                                onClearUrlResult = { viewModel.clearUrlImportResult() },
                                onAnalyzeWithAi = { bmp, title -> viewModel.analyzeGarmentWithAi(bmp, title) },
                                onResetAiState = { viewModel.resetGarmentAiState() },
                                onSaveGarment = { draft ->
                                    viewModel.saveGarment(draft) {
                                        navController.popBackStack()
                                    }
                                },
                                onSaveMultipleGallery = { uris, group, sub, rot, aspect, iso ->
                                    viewModel.saveMultipleGalleryItems(uris, group, sub, rot, aspect, iso) {
                                        navController.popBackStack()
                                    }
                                },
                                onClearSharedInput = { viewModel.clearSharedInput() },
                                onNavigateBack = {
                                    viewModel.clearEditingDraft()
                                    navController.popBackStack()
                                },
                            )
                        }

                        composable(
                            route = "${WardrobeRoutes.ITEM_DETAIL}/{itemId}",
                            arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
                        ) { entry ->
                            val itemId = entry.arguments?.getString("itemId").orEmpty()
                            val item by viewModel.observeItemById(itemId).collectAsStateWithLifecycle(initialValue = null)
                            val history by viewModel.observeStatusHistory(itemId).collectAsStateWithLifecycle(initialValue = emptyList())
                            ItemDetailScreen(
                                item = item,
                                history = history,
                                onBack = { navController.popBackStack() },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onMarkWorn = { g -> viewModel.markItemsWorn(listOf(g.id)) },
                                onChangeStatus = { id, status -> viewModel.changeItemStatus(id, status) },
                                onReserveForEvent = { navController.navigate(BottomNavTab.CALENDAR.route) },
                                onAddToOutfit = { id ->
                                    viewModel.prefillOutfitBuilder(listOf(id))
                                    navController.navigate(BottomNavTab.OUTFITS.route)
                                },
                                onEdit = { g ->
                                    viewModel.startEditingItem(g)
                                    navController.navigate(WardrobeRoutes.ADD_ITEM)
                                },
                                onDelete = { g ->
                                    viewModel.deleteItem(g) {
                                        navController.popBackStack()
                                    }
                                },
                            )
                        }

                        composable(WardrobeRoutes.AI_STYLIST) {
                            AiStylistScreen(
                                allItems = allItems,
                                messages = stylistMessages,
                                stylistState = stylistState,
                                onSendPrompt = { viewModel.askAiStylist(it) },
                                onFeedback = { s, liked -> viewModel.recordSuggestionFeedback(s, liked) },
                                onUseSuggestionInStudio = { ids ->
                                    viewModel.prefillOutfitBuilder(ids)
                                    navController.navigate(BottomNavTab.OUTFITS.route)
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(WardrobeRoutes.INSIGHTS) {
                            InsightsScreen(
                                allItems = allItems,
                                outfits = outfits,
                                wearLogs = wearLogs,
                                onOpenItemDetail = { id ->
                                    navController.navigate("${WardrobeRoutes.ITEM_DETAIL}/$id")
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(WardrobeRoutes.SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                categories = categories,
                                syncState = syncState,
                                hasSampleData = hasSampleData,
                                onUpdatePreferences = { viewModel.updatePreferences(it) },
                                onAddCustomCategory = { g, s, req -> viewModel.addCustomCategory(g, s, req) },
                                onDeleteCustomCategory = { viewModel.deleteCustomCategory(it) },
                                onSyncNow = { viewModel.triggerCloudSync() },
                                onLoadSampleData = { viewModel.loadSampleData() },
                                onClearSampleData = { viewModel.clearSampleData() },
                                onExportJson = { viewModel.exportDataJson() },
                                onWipeAllData = { viewModel.wipeAllData() },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
