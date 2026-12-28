package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.GarmentAiAnalysis
import com.example.ai.GeminiAiService
import com.example.data.cloud.FirestoreSyncService
import com.example.data.cloud.SyncSummary
import com.example.data.engine.SmartOutfitEngine
import com.example.data.local.CalendarEventEntity
import com.example.data.local.CareInstructionEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ClothingItemEntity
import com.example.data.local.ItemStatusHistoryEntity
import com.example.data.local.LaundryBatchEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.OutfitItemEntity
import com.example.data.local.OutfitReservationEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.local.WearLogEntity
import com.example.data.media.CropAspect
import com.example.data.media.MediaStorageService
import com.example.data.media.UrlImportResult
import com.example.data.model.AddGarmentDraft
import com.example.data.model.ClothingStatus
import com.example.data.model.SmartOutfitSuggestion
import com.example.data.repository.ReservationResult
import com.example.data.repository.WardrobeRepository
import com.example.data.sample.SAMPLE_DATA_TAG
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class ClosetSort(val label: String) {
    RECENTLY_ADDED("Recent"),
    RECENTLY_WORN("Last Worn"),
    MOST_WORN("Most Worn"),
    NAME("Name"),
}

sealed interface AiUiState<out T> {
    data object Idle : AiUiState<Nothing>
    data class Loading(val status: String = "Thinking...") : AiUiState<Nothing>
    data class Success<T>(val data: T) : AiUiState<T>
    data class Error(val message: String) : AiUiState<Nothing>
}

data class StylistMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val suggestions: List<SmartOutfitSuggestion> = emptyList(),
)

data class DashboardMetrics(
    val totalItems: Int = 0,
    val availableItems: Int = 0,
    val inLaundryItems: Int = 0,
    val reservedItems: Int = 0,
    val awaitingIroningItems: Int = 0,
)

class WardrobeViewModel(
    val repository: WardrobeRepository,
    val mediaService: MediaStorageService,
    private val geminiAiService: GeminiAiService,
    private val syncService: FirestoreSyncService,
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureSeededDefaults()
        }
    }

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allItems: StateFlow<List<ClothingItemEntity>> = repository.allItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasSampleData: StateFlow<Boolean> = allItems
        .map { list ->
            list.any { it.id.startsWith("sample_item_") || it.notes.contains(SAMPLE_DATA_TAG) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val outfits: StateFlow<List<OutfitEntity>> = repository.allOutfits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val outfitItems: StateFlow<List<OutfitItemEntity>> = repository.allOutfitItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wearLogs: StateFlow<List<WearLogEntity>> = repository.wearLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val laundryBatches: StateFlow<List<LaundryBatchEntity>> = repository.laundryBatches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentStatusHistory: StateFlow<List<ItemStatusHistoryEntity>> = repository.recentStatusHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val calendarEvents: StateFlow<List<CalendarEventEntity>> = repository.calendarEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reservations: StateFlow<List<OutfitReservationEntity>> = repository.reservations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val careInstructions: StateFlow<List<CareInstructionEntity>> = repository.careInstructions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferencesEntity> = combine(repository.preferences) { arr ->
        arr.firstOrNull() ?: UserPreferencesEntity()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferencesEntity())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(allItems) { arr ->
        val active = arr.first().filter { !it.isArchived }
        DashboardMetrics(
            totalItems = active.sumOf { it.quantity.coerceAtLeast(1) },
            availableItems = active.filter {
                ClothingStatus.fromRaw(it.status).isAvailableForWear
            }.sumOf { it.quantity.coerceAtLeast(1) },
            inLaundryItems = active.filter {
                ClothingStatus.fromRaw(it.status).isInLaundryFlow
            }.sumOf { it.quantity.coerceAtLeast(1) },
            reservedItems = active.filter {
                it.status == ClothingStatus.RESERVED.name
            }.sumOf { it.quantity.coerceAtLeast(1) },
            awaitingIroningItems = active.filter {
                it.status == ClothingStatus.IRONING.name
            }.sumOf { it.quantity.coerceAtLeast(1) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val smartSuggestions: StateFlow<List<SmartOutfitSuggestion>> = combine(
        allItems,
        reservations,
        preferences,
    ) { items, resList, prefs ->
        val today = LocalDate.now().toEpochDay()
        val reservedToday = resList
            .filter { it.dateEpochDay == today && it.status == "PLANNED" }
            .flatMap { it.reservedItemIdsCsv.split(",").filter(String::isNotBlank) }
            .toSet()
        val liked = prefs.likedStyleTagsCsv.split(",").filter(String::isNotBlank).toSet()
        val rejected = prefs.rejectedStyleTagsCsv.split(",").filter(String::isNotBlank).toSet()
        SmartOutfitEngine.suggestCombinations(
            allItems = items,
            reservedItemIds = reservedToday,
            likedTags = liked,
            rejectedTags = rejected,
            limit = 4,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // One-off UI messages
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // Shared draft / Add Item & Share Intent state
    private val _sharedDraftUrl = MutableStateFlow<String?>(null)
    val sharedDraftUrl: StateFlow<String?> = _sharedDraftUrl.asStateFlow()

    private val _sharedDraftImageUri = MutableStateFlow<Uri?>(null)
    val sharedDraftImageUri: StateFlow<Uri?> = _sharedDraftImageUri.asStateFlow()

    private val _editingDraft = MutableStateFlow<AddGarmentDraft?>(null)
    val editingDraft: StateFlow<AddGarmentDraft?> = _editingDraft.asStateFlow()

    private val _preselectedOutfitItemIds = MutableStateFlow<List<String>>(emptyList())
    val preselectedOutfitItemIds: StateFlow<List<String>> = _preselectedOutfitItemIds.asStateFlow()

    // AI garment recognition state
    private val _garmentAiState = MutableStateFlow<AiUiState<GarmentAiAnalysis>>(AiUiState.Idle)
    val garmentAiState: StateFlow<AiUiState<GarmentAiAnalysis>> = _garmentAiState.asStateFlow()

    // AI Stylist chat state
    private val _stylistMessages = MutableStateFlow<List<StylistMessage>>(emptyList())
    val stylistMessages: StateFlow<List<StylistMessage>> = _stylistMessages.asStateFlow()

    private val _stylistState = MutableStateFlow<AiUiState<Unit>>(AiUiState.Idle)
    val stylistState: StateFlow<AiUiState<Unit>> = _stylistState.asStateFlow()

    // Cloud Sync state
    private val _syncState = MutableStateFlow<AiUiState<SyncSummary>>(AiUiState.Idle)
    val syncState: StateFlow<AiUiState<SyncSummary>> = _syncState.asStateFlow()

    // URL import state
    private val _urlImportState = MutableStateFlow<UrlImportResult?>(null)
    val urlImportState: StateFlow<UrlImportResult?> = _urlImportState.asStateFlow()

    private val _isImportingUrl = MutableStateFlow(false)
    val isImportingUrl: StateFlow<Boolean> = _isImportingUrl.asStateFlow()

    fun observeItemById(id: String): Flow<ClothingItemEntity?> = repository.observeItemById(id)
    fun observeStatusHistory(itemId: String): Flow<List<ItemStatusHistoryEntity>> =
        repository.observeStatusHistory(itemId)

    fun notify(message: String) {
        _messages.tryEmit(message)
    }

    fun setSharedInput(url: String?, imageUri: Uri?) {
        _sharedDraftUrl.value = url
        _sharedDraftImageUri.value = imageUri
    }

    fun clearSharedInput() {
        _sharedDraftUrl.value = null
        _sharedDraftImageUri.value = null
    }

    fun startEditingItem(item: ClothingItemEntity) {
        _editingDraft.value = AddGarmentDraft(
            id = item.id,
            name = item.name,
            categoryGroup = item.categoryGroup,
            subcategory = item.subcategory,
            quantity = item.quantity,
            color = item.color,
            brand = item.brand,
            size = item.size,
            fabric = item.fabric,
            purchaseDateEpochMillis = item.purchaseDateEpochMillis,
            price = item.price,
            storageLocation = item.storageLocation,
            careInstructions = item.careInstructions,
            notes = item.notes,
            imagePath = item.imagePath,
            sourceUrl = item.sourceUrl,
            formality = item.formality,
            isFavorite = item.isFavorite,
        )
    }

    fun clearEditingDraft() {
        _editingDraft.value = null
        _garmentAiState.value = AiUiState.Idle
        _urlImportState.value = null
    }

    fun prefillOutfitBuilder(itemIds: List<String>) {
        _preselectedOutfitItemIds.value = itemIds.distinct()
    }

    fun consumePrefilledOutfitItems(): List<String> {
        val current = _preselectedOutfitItemIds.value
        _preselectedOutfitItemIds.value = emptyList()
        return current
    }

    fun saveGarment(draft: AddGarmentDraft, onSaved: (ClothingItemEntity) -> Unit = {}) {
        viewModelScope.launch {
            val saved = repository.saveGarment(draft)
            _messages.tryEmit(if (draft.id == null) "Added ${saved.name}" else "Updated ${saved.name}")
            _editingDraft.value = null
            _garmentAiState.value = AiUiState.Idle
            onSaved(saved)
        }
    }

    fun saveMultipleGalleryItems(
        uris: List<Uri>,
        categoryGroup: String,
        subcategory: String,
        rotation: Float = 0f,
        aspect: CropAspect = CropAspect.PORTRAIT_4_5,
        isolateBg: Boolean = false,
        onDone: (Int) -> Unit,
    ) {
        viewModelScope.launch {
            var count = 0
            for ((index, uri) in uris.withIndex()) {
                val bmp = mediaService.loadBitmapFromUri(uri) ?: continue
                val transformed = mediaService.transformBitmap(bmp, rotation, aspect, isolateBg)
                val path = mediaService.saveBitmapPrivately(transformed)
                repository.saveGarment(
                    AddGarmentDraft(
                        name = "$subcategory ${index + 1}",
                        categoryGroup = categoryGroup,
                        subcategory = subcategory,
                        imagePath = path,
                    ),
                )
                count++
            }
            _messages.tryEmit("Added $count garment${if (count == 1) "" else "s"} from gallery")
            onDone(count)
        }
    }

    fun importFromUrl(rawUrl: String) {
        viewModelScope.launch {
            _isImportingUrl.value = true
            _urlImportState.value = null
            val result = mediaService.importFromUrl(rawUrl)
            _urlImportState.value = result
            _isImportingUrl.value = false
        }
    }

    fun clearUrlImportResult() {
        _urlImportState.value = null
    }

    fun analyzeGarmentWithAi(bitmap: Bitmap?, titleHint: String = "") {
        viewModelScope.launch {
            _garmentAiState.value = AiUiState.Loading("Analyzing garment with Gemini...")
            val result = geminiAiService.analyzeGarment(bitmap, titleHint)
            result.fold(
                onSuccess = { analysis -> _garmentAiState.value = AiUiState.Success(analysis) },
                onFailure = { err ->
                    _garmentAiState.value = AiUiState.Error(err.message ?: "AI recognition failed.")
                },
            )
        }
    }

    fun resetGarmentAiState() {
        _garmentAiState.value = AiUiState.Idle
    }

    fun askAiStylist(question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return
        val userMsg = StylistMessage(isUser = true, text = trimmed)
        _stylistMessages.value = _stylistMessages.value + userMsg
        _stylistState.value = AiUiState.Loading("Checking your clean, available wardrobe...")

        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val reservedToday = reservations.value
                .filter { it.dateEpochDay == today && it.status == "PLANNED" }
                .flatMap { it.reservedItemIdsCsv.split(",").filter(String::isNotBlank) }
                .toSet()

            val available = allItems.value.filter { item ->
                !item.isArchived &&
                    ClothingStatus.fromRaw(item.status).isAvailableForWear &&
                    item.id !in reservedToday
            }
            val prefs = preferences.value
            val result = geminiAiService.askStylist(
                question = trimmed,
                availableItems = available,
                likedHints = prefs.likedStyleTagsCsv,
                rejectedHints = prefs.rejectedStyleTagsCsv,
                onPartialUpdate = { status ->
                    _stylistState.value = AiUiState.Loading(status)
                },
            )
            result.fold(
                onSuccess = { resp ->
                    _stylistMessages.value = _stylistMessages.value + StylistMessage(
                        isUser = false,
                        text = resp.replyText,
                        suggestions = resp.suggestions,
                    )
                    _stylistState.value = AiUiState.Success(Unit)
                },
                onFailure = { err ->
                    _stylistState.value = AiUiState.Error(err.message ?: "AI Stylist failed.")
                },
            )
        }
    }

    fun recordSuggestionFeedback(suggestion: SmartOutfitSuggestion, liked: Boolean) {
        viewModelScope.launch {
            val items = allItems.value.filter { it.id in suggestion.itemIds }
            val tag = items.take(2).joinToString("_") { it.color.ifBlank { it.subcategory }.lowercase() }
                .ifBlank { suggestion.occasion.lowercase() }
            repository.recordStylistFeedback(liked, tag)
            _messages.tryEmit(if (liked) "Saved preference — will suggest more like this" else "Noted — we'll adjust future picks")
        }
    }

    fun toggleFavorite(item: ClothingItemEntity) {
        viewModelScope.launch { repository.toggleFavorite(item) }
    }

    fun changeItemStatus(itemId: String, status: ClothingStatus, note: String = "") {
        viewModelScope.launch {
            repository.changeItemStatus(itemId, status, note)
            _messages.tryEmit("Moved to ${status.label}")
        }
    }

    fun markItemsWorn(
        itemIds: List<String>,
        outfitId: String? = null,
        outfitName: String? = null,
        occasion: String = "Daily",
    ) {
        viewModelScope.launch {
            repository.markItemsWorn(itemIds, outfitId, outfitName, occasion)
            _messages.tryEmit("Recorded as worn")
        }
    }

    fun deleteItem(item: ClothingItemEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteItemSoft(item)
            _messages.tryEmit("Removed ${item.name}")
            onDone()
        }
    }

    fun createLaundryBatch(
        label: String,
        itemIds: List<String>,
        careNote: String,
        stage: ClothingStatus = ClothingStatus.WASHING,
    ) {
        viewModelScope.launch {
            val batch = repository.createLaundryBatchAndMoveItems(label, itemIds, careNote, stage)
            if (batch != null) _messages.tryEmit("Created batch: ${batch.label}")
        }
    }

    fun bulkMoveStatus(itemIds: List<String>, targetStatus: ClothingStatus, note: String = "") {
        viewModelScope.launch {
            repository.bulkMoveItemsStatus(itemIds, targetStatus, note)
            _messages.tryEmit("Moved ${itemIds.size} item${if (itemIds.size == 1) "" else "s"} to ${targetStatus.label}")
        }
    }

    fun advanceBatch(batch: LaundryBatchEntity, stage: ClothingStatus) {
        viewModelScope.launch { repository.advanceLaundryBatch(batch, stage) }
    }

    fun saveOutfit(
        outfitId: String? = null,
        name: String,
        occasion: String,
        formality: String,
        tagsCsv: String,
        isFavorite: Boolean,
        notes: String,
        itemIds: List<String>,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.saveOutfit(outfitId, name, occasion, formality, tagsCsv, isFavorite, notes, itemIds)
            _messages.tryEmit("Saved outfit \"$name\"")
            onDone()
        }
    }

    fun duplicateOutfit(outfit: OutfitEntity) {
        viewModelScope.launch {
            repository.duplicateOutfit(outfit)
            _messages.tryEmit("Duplicated \"${outfit.name}\"")
        }
    }

    fun toggleOutfitFavorite(outfit: OutfitEntity) {
        viewModelScope.launch { repository.toggleOutfitFavorite(outfit) }
    }

    fun deleteOutfit(outfitId: String) {
        viewModelScope.launch {
            repository.deleteOutfit(outfitId)
            _messages.tryEmit("Deleted outfit (wear history preserved)")
        }
    }

    fun createEventAndReservation(
        title: String,
        dateEpochDay: Long,
        timeLabel: String,
        occasion: String,
        notes: String,
        primaryOutfitId: String?,
        altOutfitId: String?,
        reminderEnabled: Boolean,
        onResult: (ReservationResult) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.createEventWithReservation(
                title, dateEpochDay, timeLabel, occasion, notes, primaryOutfitId, altOutfitId, reminderEnabled,
            )
            when (res) {
                is ReservationResult.Success -> _messages.tryEmit("Event \"$title\" saved")
                is ReservationResult.Conflict -> _messages.tryEmit(
                    "Conflict: ${res.conflictingItemNames.joinToString(", ")} already reserved",
                )
            }
            onResult(res)
        }
    }

    fun logActualOutfitWorn(
        reservation: OutfitReservationEntity,
        actualOutfitId: String?,
        actualItemIds: List<String>,
        occasion: String,
    ) {
        viewModelScope.launch {
            repository.recordActualOutfitForReservation(reservation, actualOutfitId, actualItemIds, occasion)
            _messages.tryEmit("Actual outfit logged to wear history")
        }
    }

    fun deleteEvent(eventId: String, reservation: OutfitReservationEntity?) {
        viewModelScope.launch {
            repository.deleteEvent(eventId, reservation)
            _messages.tryEmit("Event removed")
        }
    }

    fun addCustomCategory(group: String, subcategory: String, requiresPhoto: Boolean) {
        viewModelScope.launch {
            repository.saveCustomCategory(group, subcategory, requiresPhoto)
            _messages.tryEmit("Added category \"$subcategory\"")
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch { repository.deleteCustomCategory(categoryId) }
    }

    fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        viewModelScope.launch { repository.updatePreferences(transform) }
    }

    fun triggerCloudSync() {
        viewModelScope.launch {
            _syncState.value = AiUiState.Loading("Syncing with Cloud Firestore...")
            val result = syncService.syncAll()
            result.fold(
                onSuccess = { summary ->
                    _syncState.value = AiUiState.Success(summary)
                    _messages.tryEmit("Synced ${summary.pushedItems}↑ ${summary.pulledItems}↓ items")
                },
                onFailure = { err ->
                    _syncState.value = AiUiState.Error(err.message ?: "Cloud sync failed.")
                    _messages.tryEmit("Sync error: ${err.message}")
                },
            )
        }
    }

    suspend fun exportDataJson(): String = repository.exportAllDataAsJson()

    fun loadSampleData() {
        viewModelScope.launch {
            repository.loadSampleData()
            _messages.tryEmit("Loaded sample wardrobe for testing")
        }
    }

    fun clearSampleData() {
        viewModelScope.launch {
            val count = repository.clearSampleDataOnly()
            _messages.tryEmit("Removed $count sample item${if (count == 1) "" else "s"}")
        }
    }

    fun wipeAllData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.wipeAllWardrobeData()
            _stylistMessages.value = emptyList()
            _messages.tryEmit("All local wardrobe data cleared")
            onDone()
        }
    }

    class Factory(
        private val repository: WardrobeRepository,
        private val mediaService: MediaStorageService,
        private val geminiAiService: GeminiAiService,
        private val syncService: FirestoreSyncService,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WardrobeViewModel(repository, mediaService, geminiAiService, syncService) as T
        }
    }
}
