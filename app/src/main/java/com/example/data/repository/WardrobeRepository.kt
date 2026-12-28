package com.example.data.repository

import android.content.SharedPreferences
import androidx.room.withTransaction
import com.example.data.local.CalendarEventEntity
import com.example.data.local.CareInstructionEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ClothingItemEntity
import com.example.data.local.ItemStatusHistoryEntity
import com.example.data.local.LaundryBatchEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.OutfitItemEntity
import com.example.data.local.OutfitReservationEntity
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.local.WardrobeDao
import com.example.data.local.WardrobeDatabase
import com.example.data.local.WearLogEntity
import com.example.data.media.MediaStorageService
import com.example.data.model.AddGarmentDraft
import com.example.data.model.ClothingStatus
import com.example.data.model.OutfitSlot
import com.example.data.model.SyncState
import com.example.data.sample.SAMPLE_DATA_TAG
import com.example.data.sample.SampleWardrobeData
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private const val PREF_SAMPLE_SEED_DONE = "sample_seed_done_v1"

sealed interface ReservationResult {
    data class Success(val reservationId: String) : ReservationResult
    data class Conflict(val conflictingItemNames: List<String>) : ReservationResult
}

class WardrobeRepository(
    private val database: WardrobeDatabase,
    private val dao: WardrobeDao,
    private val mediaService: MediaStorageService,
    private val metaPrefs: SharedPreferences? = null,
) {
    val activeUser: Flow<UserEntity?> = dao.observeActiveUser()
    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()
    val allItems: Flow<List<ClothingItemEntity>> = dao.observeAllItems()
    val allOutfits: Flow<List<OutfitEntity>> = dao.observeAllOutfits()
    val allOutfitItems: Flow<List<OutfitItemEntity>> = dao.observeAllOutfitItems()
    val wearLogs: Flow<List<WearLogEntity>> = dao.observeWearLogs()
    val laundryBatches: Flow<List<LaundryBatchEntity>> = dao.observeLaundryBatches()
    val recentStatusHistory: Flow<List<ItemStatusHistoryEntity>> = dao.observeRecentStatusHistory()
    val calendarEvents: Flow<List<CalendarEventEntity>> = dao.observeCalendarEvents()
    val reservations: Flow<List<OutfitReservationEntity>> = dao.observeReservations()
    val careInstructions: Flow<List<CareInstructionEntity>> = dao.observeCareInstructions()
    val preferences: Flow<UserPreferencesEntity?> = dao.observePreferences()

    fun observeItemById(id: String): Flow<ClothingItemEntity?> = dao.observeItemById(id)
    fun observeStatusHistory(itemId: String): Flow<List<ItemStatusHistoryEntity>> =
        dao.observeStatusHistoryForItem(itemId)

    suspend fun ensureSeededDefaults() {
        if (dao.countCategories() == 0) {
            dao.insertCategories(WardrobeDatabase.defaultCategories())
        }
        if (dao.countCareInstructions() == 0) {
            dao.insertCareInstructions(WardrobeDatabase.defaultCareInstructions())
        }
        if (dao.getPreferencesOnce() == null) {
            dao.upsertPreferences(UserPreferencesEntity())
        }
        // Populate sample wardrobe data once on first launch so the 3D closet rack can be explored right away.
        val alreadySeeded = metaPrefs?.getBoolean(PREF_SAMPLE_SEED_DONE, false) ?: false
        if (!alreadySeeded && dao.getAllItemsOnce().isEmpty()) {
            loadSampleData()
        }
    }

    suspend fun loadSampleData() {
        val bundle = SampleWardrobeData.create()
        database.withTransaction {
            dao.upsertItems(bundle.items)
            dao.upsertOutfits(bundle.outfits)
            dao.insertOutfitItems(bundle.outfitItems)
            dao.insertWearLogs(bundle.wearLogs)
            dao.upsertLaundryBatches(bundle.laundryBatches)
            dao.insertStatusHistories(bundle.statusHistory)
            dao.upsertCalendarEvents(bundle.events)
            dao.upsertReservations(bundle.reservations)
        }
        metaPrefs?.edit()?.putBoolean(PREF_SAMPLE_SEED_DONE, true)?.apply()
    }

    suspend fun clearSampleDataOnly(): Int {
        var removedCount = 0
        database.withTransaction {
            val sampleItems = dao.getAllItemsOnce().filter {
                it.id.startsWith("sample_item_") || it.notes.contains(SAMPLE_DATA_TAG)
            }
            removedCount = sampleItems.size
            val sampleItemIds = sampleItems.map { it.id }.toSet()

            val sampleOutfits = dao.getAllOutfitsOnce().filter {
                it.id.startsWith("sample_outfit_") || it.notes.contains(SAMPLE_DATA_TAG)
            }
            for (outfit in sampleOutfits) {
                dao.deleteOutfitItems(outfit.id)
                dao.hardDeleteOutfit(outfit.id)
            }

            val events = dao.getCalendarEventsOnce().filter {
                it.id.startsWith("sample_event_") || it.notes.contains(SAMPLE_DATA_TAG)
            }
            for (event in events) {
                dao.deleteCalendarEvent(event.id)
            }

            for (resId in listOf("sample_res_today", "sample_res_dinner")) {
                dao.deleteReservation(resId)
            }
            dao.deleteLaundryBatch("sample_batch_darks")
            dao.clearSampleWearLogs()
            dao.clearSampleStatusHistory()

            for (id in sampleItemIds) {
                dao.hardDeleteItem(id)
            }
        }
        metaPrefs?.edit()?.putBoolean(PREF_SAMPLE_SEED_DONE, true)?.apply()
        return removedCount
    }

    suspend fun upsertUser(user: UserEntity) = dao.upsertUser(user)
    suspend fun clearUsers() = dao.clearUsers()

    suspend fun saveCustomCategory(groupName: String, subcategoryName: String, requiresPhoto: Boolean) {
        val cleaned = subcategoryName.trim()
        if (cleaned.isBlank()) return
        dao.upsertCategory(
            CategoryEntity(
                id = "custom_${UUID.randomUUID()}",
                groupName = groupName,
                subcategoryName = cleaned,
                requiresPhoto = requiresPhoto,
                isCustom = true,
                sortOrder = 100,
                syncState = SyncState.PENDING_UPSERT.name,
            ),
        )
    }

    suspend fun deleteCustomCategory(categoryId: String) = dao.deleteCustomCategory(categoryId)

    suspend fun saveGarment(draft: AddGarmentDraft): ClothingItemEntity {
        val now = System.currentTimeMillis()
        val existing = draft.id?.let { dao.getItemByIdOnce(it) }
        val item = ClothingItemEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = draft.name.trim(),
            imagePath = draft.imagePath,
            cloudImageRef = existing?.cloudImageRef,
            sourceUrl = draft.sourceUrl,
            categoryGroup = draft.categoryGroup,
            subcategory = draft.subcategory,
            quantity = draft.quantity.coerceIn(1, 999),
            color = draft.color.trim(),
            brand = draft.brand.trim(),
            size = draft.size.trim(),
            fabric = draft.fabric.trim(),
            purchaseDateEpochMillis = draft.purchaseDateEpochMillis,
            price = draft.price,
            status = existing?.status ?: ClothingStatus.AVAILABLE.name,
            formality = draft.formality,
            storageLocation = draft.storageLocation.trim(),
            lastWornEpochMillis = existing?.lastWornEpochMillis,
            wearCount = existing?.wearCount ?: 0,
            laundryCount = existing?.laundryCount ?: 0,
            isFavorite = draft.isFavorite,
            isArchived = existing?.isArchived ?: false,
            careInstructions = draft.careInstructions.trim(),
            notes = draft.notes.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncState = SyncState.PENDING_UPSERT.name,
        )
        database.withTransaction {
            dao.upsertItem(item)
            if (existing == null) {
                dao.insertStatusHistory(
                    ItemStatusHistoryEntity(
                        clothingItemId = item.id,
                        clothingItemNameSnapshot = item.name,
                        fromStatus = "NEW",
                        toStatus = item.status,
                        note = "Added to closet",
                        timestamp = now,
                    ),
                )
            }
        }
        return item
    }

    suspend fun toggleFavorite(item: ClothingItemEntity) {
        dao.updateItem(
            item.copy(
                isFavorite = !item.isFavorite,
                updatedAt = System.currentTimeMillis(),
                syncState = SyncState.PENDING_UPSERT.name,
            ),
        )
    }

    suspend fun deleteItemSoft(item: ClothingItemEntity) {
        mediaService.deleteLocalImage(item.imagePath)
        dao.markItemSyncState(item.id, SyncState.PENDING_DELETE.name)
    }

    suspend fun changeItemStatus(
        itemId: String,
        newStatus: ClothingStatus,
        note: String = "",
        batchId: String? = null,
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val item = dao.getItemByIdOnce(itemId) ?: return@withTransaction
            val fromStatus = ClothingStatus.fromRaw(item.status)
            val laundryIncrement = if (
                newStatus == ClothingStatus.WASHING && fromStatus != ClothingStatus.WASHING
            ) 1 else 0
            val archived = newStatus == ClothingStatus.ARCHIVED
            dao.updateItem(
                item.copy(
                    status = newStatus.name,
                    laundryCount = item.laundryCount + laundryIncrement,
                    isArchived = archived,
                    updatedAt = now,
                    syncState = SyncState.PENDING_UPSERT.name,
                ),
            )
            dao.insertStatusHistory(
                ItemStatusHistoryEntity(
                    clothingItemId = item.id,
                    clothingItemNameSnapshot = item.name,
                    fromStatus = fromStatus.name,
                    toStatus = newStatus.name,
                    batchId = batchId,
                    note = note.ifBlank { "Updated to ${newStatus.label}" },
                    timestamp = now,
                ),
            )
        }
    }

    suspend fun markItemsWorn(
        itemIds: List<String>,
        outfitId: String? = null,
        outfitName: String? = null,
        occasion: String = "Daily",
        dateEpochDay: Long = LocalDate.now().toEpochDay(),
        markAsWornStatus: Boolean = true,
    ) {
        if (itemIds.isEmpty()) return
        val now = System.currentTimeMillis()
        database.withTransaction {
            val items = itemIds.mapNotNull { dao.getItemByIdOnce(it) }
            if (items.isEmpty()) return@withTransaction

            for (item in items) {
                val updatedStatus = if (markAsWornStatus) ClothingStatus.WORN.name else item.status
                dao.updateItem(
                    item.copy(
                        status = updatedStatus,
                        wearCount = item.wearCount + 1,
                        lastWornEpochMillis = now,
                        updatedAt = now,
                        syncState = SyncState.PENDING_UPSERT.name,
                    ),
                )
                if (markAsWornStatus) {
                    dao.insertStatusHistory(
                        ItemStatusHistoryEntity(
                            clothingItemId = item.id,
                            clothingItemNameSnapshot = item.name,
                            fromStatus = item.status,
                            toStatus = ClothingStatus.WORN.name,
                            note = outfitName?.let { "Worn in $it" } ?: "Marked as worn",
                            timestamp = now,
                        ),
                    )
                }
            }

            if (outfitId != null) {
                val outfit = dao.getOutfitByIdOnce(outfitId)
                if (outfit != null) {
                    dao.upsertOutfit(
                        outfit.copy(
                            wearCount = outfit.wearCount + 1,
                            lastWornEpochMillis = now,
                            updatedAt = now,
                            syncState = SyncState.PENDING_UPSERT.name,
                        ),
                    )
                }
            }

            // Immutable wear log with snapshots preserved even if outfit/items change later.
            dao.insertWearLog(
                WearLogEntity(
                    dateEpochDay = dateEpochDay,
                    wornAtEpochMillis = now,
                    outfitId = outfitId,
                    outfitNameSnapshot = outfitName,
                    itemIdsCsv = items.joinToString(",") { it.id },
                    itemNamesSnapshotCsv = items.joinToString("||") { it.name },
                    itemCategoriesSnapshotCsv = items.joinToString(",") { it.subcategory },
                    occasion = occasion,
                ),
            )
        }
    }

    suspend fun createLaundryBatchAndMoveItems(
        label: String,
        itemIds: List<String>,
        careNote: String,
        initialStage: ClothingStatus = ClothingStatus.WASHING,
    ): LaundryBatchEntity? {
        if (itemIds.isEmpty()) return null
        val now = System.currentTimeMillis()
        val batch = LaundryBatchEntity(
            label = label.trim().ifBlank { "Laundry Batch" },
            currentStage = initialStage.name,
            itemCount = itemIds.size,
            careNote = careNote.trim(),
            washedAtEpochMillis = if (initialStage == ClothingStatus.WASHING) now else null,
            driedAtEpochMillis = if (initialStage == ClothingStatus.DRYING) now else null,
            ironedAtEpochMillis = if (initialStage == ClothingStatus.IRONING) now else null,
            createdAt = now,
            updatedAt = now,
        )
        database.withTransaction {
            dao.upsertLaundryBatch(batch)
            bulkMoveItemsStatus(itemIds, initialStage, careNote.ifBlank { "Batch: ${batch.label}" }, batch.id)
        }
        return batch
    }

    suspend fun bulkMoveItemsStatus(
        itemIds: List<String>,
        targetStatus: ClothingStatus,
        note: String = "",
        batchId: String? = null,
    ) {
        if (itemIds.isEmpty()) return
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = itemIds.mapNotNull { dao.getItemByIdOnce(it) }
            val washingIds = existing.filter {
                targetStatus == ClothingStatus.WASHING && it.status != ClothingStatus.WASHING.name
            }.map { it.id }
            val otherIds = existing.map { it.id } - washingIds.toSet()

            if (washingIds.isNotEmpty()) {
                dao.bulkUpdateItemStatus(washingIds, targetStatus.name, 1, now)
            }
            if (otherIds.isNotEmpty()) {
                dao.bulkUpdateItemStatus(otherIds, targetStatus.name, 0, now)
            }

            val historyEntries = existing.map { item ->
                ItemStatusHistoryEntity(
                    clothingItemId = item.id,
                    clothingItemNameSnapshot = item.name,
                    fromStatus = item.status,
                    toStatus = targetStatus.name,
                    batchId = batchId,
                    note = note.ifBlank { "Bulk moved to ${targetStatus.label}" },
                    timestamp = now,
                )
            }
            dao.insertStatusHistories(historyEntries)
        }
    }

    suspend fun advanceLaundryBatch(batch: LaundryBatchEntity, nextStage: ClothingStatus) {
        val now = System.currentTimeMillis()
        dao.upsertLaundryBatch(
            batch.copy(
                currentStage = nextStage.name,
                washedAtEpochMillis = if (nextStage == ClothingStatus.WASHING) now else batch.washedAtEpochMillis,
                driedAtEpochMillis = if (nextStage == ClothingStatus.DRYING) now else batch.driedAtEpochMillis,
                ironedAtEpochMillis = if (nextStage == ClothingStatus.IRONING) now else batch.ironedAtEpochMillis,
                completedAtEpochMillis = if (nextStage == ClothingStatus.AVAILABLE) now else batch.completedAtEpochMillis,
                updatedAt = now,
                syncState = SyncState.PENDING_UPSERT.name,
            ),
        )
    }

    suspend fun saveOutfit(
        outfitId: String? = null,
        name: String,
        occasion: String,
        formality: String,
        tagsCsv: String,
        isFavorite: Boolean,
        notes: String,
        selectedItemIds: List<String>,
    ): OutfitEntity {
        val now = System.currentTimeMillis()
        val existing = outfitId?.let { dao.getOutfitByIdOnce(it) }
        val outfit = OutfitEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Untitled Outfit" },
            occasion = occasion.trim().ifBlank { "Casual" },
            formality = formality,
            tagsCsv = tagsCsv.trim(),
            isFavorite = isFavorite,
            wearCount = existing?.wearCount ?: 0,
            lastWornEpochMillis = existing?.lastWornEpochMillis,
            notes = notes.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncState = SyncState.PENDING_UPSERT.name,
        )
        val items = selectedItemIds.distinct().mapIndexedNotNull { idx, id ->
            val garment = dao.getItemByIdOnce(id) ?: return@mapIndexedNotNull null
            OutfitItemEntity(
                outfitId = outfit.id,
                clothingItemId = garment.id,
                slotRole = OutfitSlot.inferFromGroup(garment.categoryGroup, garment.subcategory).name,
                sortOrder = idx,
            )
        }
        database.withTransaction {
            dao.upsertOutfit(outfit)
            dao.deleteOutfitItems(outfit.id)
            if (items.isNotEmpty()) dao.insertOutfitItems(items)
        }
        return outfit
    }

    suspend fun duplicateOutfit(source: OutfitEntity) {
        val items = dao.getOutfitItemsOnce(source.id).map { it.clothingItemId }
        saveOutfit(
            outfitId = null,
            name = "${source.name} (Copy)",
            occasion = source.occasion,
            formality = source.formality,
            tagsCsv = source.tagsCsv,
            isFavorite = false,
            notes = source.notes,
            selectedItemIds = items,
        )
    }

    suspend fun toggleOutfitFavorite(outfit: OutfitEntity) {
        dao.upsertOutfit(
            outfit.copy(
                isFavorite = !outfit.isFavorite,
                updatedAt = System.currentTimeMillis(),
                syncState = SyncState.PENDING_UPSERT.name,
            ),
        )
    }

    suspend fun deleteOutfit(outfitId: String) {
        // Wear logs keep denormalized snapshots and are NEVER deleted.
        dao.hardDeleteOutfit(outfitId)
    }

    suspend fun createEventWithReservation(
        title: String,
        dateEpochDay: Long,
        timeLabel: String,
        occasion: String,
        notes: String,
        primaryOutfitId: String?,
        alternativeOutfitId: String?,
        reminderEnabled: Boolean,
    ): ReservationResult {
        val now = System.currentTimeMillis()
        val primaryItems = primaryOutfitId?.let { dao.getOutfitItemsOnce(it).map { oi -> oi.clothingItemId } }.orEmpty()

        // Conflict check against existing reservations on the same day.
        if (primaryItems.isNotEmpty()) {
            val existingDayRes = dao.getReservationsForDayOnce(dateEpochDay)
            val alreadyReservedIds = existingDayRes
                .flatMap { it.reservedItemIdsCsv.split(",").filter(String::isNotBlank) }
                .toSet()
            val overlapIds = primaryItems.filter { it in alreadyReservedIds }
            if (overlapIds.isNotEmpty()) {
                val names = overlapIds.mapNotNull { dao.getItemByIdOnce(it)?.name }
                return ReservationResult.Conflict(names)
            }
        }

        val event = CalendarEventEntity(
            title = title.trim(),
            dateEpochDay = dateEpochDay,
            timeLabel = timeLabel.trim(),
            occasion = occasion.trim().ifBlank { "General" },
            reminderEnabled = reminderEnabled,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now,
        )
        val reservation = OutfitReservationEntity(
            eventId = event.id,
            dateEpochDay = dateEpochDay,
            primaryOutfitId = primaryOutfitId,
            alternativeOutfitId = alternativeOutfitId,
            reservedItemIdsCsv = primaryItems.joinToString(","),
            status = "PLANNED",
            reminderEnabled = reminderEnabled,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now,
        )
        database.withTransaction {
            dao.upsertCalendarEvent(event)
            dao.upsertReservation(reservation)
            for (itemId in primaryItems) {
                val item = dao.getItemByIdOnce(itemId)
                if (item != null && ClothingStatus.fromRaw(item.status).isAvailableForWear) {
                    changeItemStatus(itemId, ClothingStatus.RESERVED, "Reserved for ${event.title}")
                }
            }
        }
        return ReservationResult.Success(reservation.id)
    }

    suspend fun recordActualOutfitForReservation(
        reservation: OutfitReservationEntity,
        actualOutfitId: String?,
        actualItemIds: List<String>,
        occasion: String,
    ) {
        val now = System.currentTimeMillis()
        val resolvedIds = if (actualItemIds.isNotEmpty()) {
            actualItemIds
        } else if (actualOutfitId != null) {
            dao.getOutfitItemsOnce(actualOutfitId).map { it.clothingItemId }
        } else {
            emptyList()
        }
        val outfitName = actualOutfitId?.let { dao.getOutfitByIdOnce(it)?.name }

        database.withTransaction {
            dao.upsertReservation(
                reservation.copy(
                    actualOutfitId = actualOutfitId,
                    actualItemIdsCsv = resolvedIds.joinToString(","),
                    status = "COMPLETED",
                    updatedAt = now,
                    syncState = SyncState.PENDING_UPSERT.name,
                ),
            )
            if (resolvedIds.isNotEmpty()) {
                markItemsWorn(
                    itemIds = resolvedIds,
                    outfitId = actualOutfitId,
                    outfitName = outfitName,
                    occasion = occasion,
                    dateEpochDay = reservation.dateEpochDay,
                    markAsWornStatus = true,
                )
            }
        }
    }

    suspend fun deleteEvent(eventId: String, relatedReservation: OutfitReservationEntity?) {
        database.withTransaction {
            if (relatedReservation != null) {
                val ids = relatedReservation.reservedItemIdsCsv.split(",").filter(String::isNotBlank)
                for (id in ids) {
                    val item = dao.getItemByIdOnce(id)
                    if (item?.status == ClothingStatus.RESERVED.name) {
                        changeItemStatus(id, ClothingStatus.AVAILABLE, "Reservation released")
                    }
                }
                dao.deleteReservation(relatedReservation.id)
            }
            dao.deleteCalendarEvent(eventId)
        }
    }

    suspend fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
        dao.upsertPreferences(transform(current).copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun recordStylistFeedback(liked: Boolean, summaryTag: String) {
        updatePreferences { prefs ->
            val cleaned = summaryTag.trim().lowercase().take(48)
            if (liked) {
                val existing = prefs.likedStyleTagsCsv.split(",").filter(String::isNotBlank).toMutableSet()
                existing.add(cleaned)
                prefs.copy(likedStyleTagsCsv = existing.take(30).joinToString(","))
            } else {
                val existing = prefs.rejectedStyleTagsCsv.split(",").filter(String::isNotBlank).toMutableSet()
                existing.add(cleaned)
                prefs.copy(rejectedStyleTagsCsv = existing.take(30).joinToString(","))
            }
        }
    }

    suspend fun exportAllDataAsJson(): String {
        val root = JSONObject()
        root.put("app", "WARDROBE OS")
        root.put("exportedAt", Instant.now().toString())

        val itemsArr = JSONArray()
        for (item in dao.getAllItemsOnce()) {
            itemsArr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("categoryGroup", item.categoryGroup)
                    put("subcategory", item.subcategory)
                    put("quantity", item.quantity)
                    put("color", item.color)
                    put("brand", item.brand)
                    put("size", item.size)
                    put("fabric", item.fabric)
                    put("price", item.price)
                    put("status", item.status)
                    put("wearCount", item.wearCount)
                    put("laundryCount", item.laundryCount)
                    put("storageLocation", item.storageLocation)
                    put("careInstructions", item.careInstructions)
                    put("notes", item.notes)
                },
            )
        }
        root.put("clothingItems", itemsArr)

        val outfitsArr = JSONArray()
        for (outfit in dao.getAllOutfitsOnce()) {
            val ids = dao.getOutfitItemsOnce(outfit.id).map { it.clothingItemId }
            outfitsArr.put(
                JSONObject().apply {
                    put("id", outfit.id)
                    put("name", outfit.name)
                    put("occasion", outfit.occasion)
                    put("formality", outfit.formality)
                    put("wearCount", outfit.wearCount)
                    put("itemIds", JSONArray(ids))
                },
            )
        }
        root.put("outfits", outfitsArr)

        val wearArr = JSONArray()
        for (log in dao.getWearLogsOnce()) {
            wearArr.put(
                JSONObject().apply {
                    put("date", LocalDate.ofEpochDay(log.dateEpochDay).toString())
                    put("outfitName", log.outfitNameSnapshot)
                    put("items", log.itemNamesSnapshotCsv.replace("||", ", "))
                    put("occasion", log.occasion)
                },
            )
        }
        root.put("wearLogs", wearArr)

        return root.toString(2)
    }

    suspend fun wipeAllWardrobeData() {
        database.withTransaction {
            dao.clearOutfitItems()
            dao.clearOutfits()
            dao.clearReservations()
            dao.clearCalendarEvents()
            dao.clearWearLogs()
            dao.clearStatusHistory()
            dao.clearLaundryBatches()
            dao.clearClothingItems()
            dao.clearCustomCategories()
        }
        mediaService.clearAllLocalImages()
        metaPrefs?.edit()?.putBoolean(PREF_SAMPLE_SEED_DONE, true)?.apply()
    }
}

fun formatEpochDayShort(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> "${date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${date.dayOfMonth}"
    }
}

fun formatEpochMillisShort(epochMillis: Long?): String {
    if (epochMillis == null) return "Never"
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return formatEpochDayShort(date.toEpochDay())
}
