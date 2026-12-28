package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WardrobeDao {
    // Users
    @Query("SELECT * FROM users LIMIT 1")
    fun observeActiveUser(): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("DELETE FROM users")
    suspend fun clearUsers()

    // Categories
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, subcategoryName ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomCategory(id: String)

    // Clothing Items
    @Query("SELECT * FROM clothing_items WHERE syncState != 'PENDING_DELETE' ORDER BY createdAt DESC")
    fun observeAllItems(): Flow<List<ClothingItemEntity>>

    @Query("SELECT * FROM clothing_items WHERE syncState != 'PENDING_DELETE' ORDER BY createdAt DESC")
    suspend fun getAllItemsOnce(): List<ClothingItemEntity>

    @Query("SELECT * FROM clothing_items WHERE id = :id LIMIT 1")
    fun observeItemById(id: String): Flow<ClothingItemEntity?>

    @Query("SELECT * FROM clothing_items WHERE id = :id LIMIT 1")
    suspend fun getItemByIdOnce(id: String): ClothingItemEntity?

    @Query("SELECT * FROM clothing_items WHERE syncState = 'PENDING_UPSERT'")
    suspend fun getPendingUpsertItems(): List<ClothingItemEntity>

    @Query("SELECT * FROM clothing_items WHERE syncState = 'PENDING_DELETE'")
    suspend fun getPendingDeleteItems(): List<ClothingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: ClothingItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<ClothingItemEntity>)

    @Update
    suspend fun updateItem(item: ClothingItemEntity)

    @Query("UPDATE clothing_items SET status = :status, laundryCount = laundryCount + :laundryDelta, updatedAt = :updatedAt, syncState = :syncState WHERE id IN (:ids)")
    suspend fun bulkUpdateItemStatus(
        ids: List<String>,
        status: String,
        laundryDelta: Int,
        updatedAt: Long,
        syncState: String = "PENDING_UPSERT",
    )

    @Query("UPDATE clothing_items SET syncState = :syncState WHERE id = :id")
    suspend fun markItemSyncState(id: String, syncState: String)

    @Query("DELETE FROM clothing_items WHERE id = :id")
    suspend fun hardDeleteItem(id: String)

    // Outfits & Outfit Items
    @Query("SELECT * FROM outfits WHERE syncState != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    fun observeAllOutfits(): Flow<List<OutfitEntity>>

    @Query("SELECT * FROM outfits WHERE syncState != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    suspend fun getAllOutfitsOnce(): List<OutfitEntity>

    @Query("SELECT * FROM outfit_items ORDER BY sortOrder ASC")
    fun observeAllOutfitItems(): Flow<List<OutfitItemEntity>>

    @Query("SELECT * FROM outfit_items WHERE outfitId = :outfitId ORDER BY sortOrder ASC")
    suspend fun getOutfitItemsOnce(outfitId: String): List<OutfitItemEntity>

    @Query("SELECT * FROM outfits WHERE id = :id LIMIT 1")
    suspend fun getOutfitByIdOnce(id: String): OutfitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutfit(outfit: OutfitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutfits(outfits: List<OutfitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutfitItems(items: List<OutfitItemEntity>)

    @Query("DELETE FROM outfit_items WHERE outfitId = :outfitId")
    suspend fun deleteOutfitItems(outfitId: String)

    @Query("DELETE FROM outfits WHERE id = :id")
    suspend fun hardDeleteOutfit(id: String)

    @Query("SELECT * FROM outfits WHERE syncState = 'PENDING_UPSERT'")
    suspend fun getPendingUpsertOutfits(): List<OutfitEntity>

    @Query("UPDATE outfits SET syncState = :syncState WHERE id = :id")
    suspend fun markOutfitSyncState(id: String, syncState: String)

    // Wear Logs (immutable history)
    @Query("SELECT * FROM wear_logs ORDER BY wornAtEpochMillis DESC")
    fun observeWearLogs(): Flow<List<WearLogEntity>>

    @Query("SELECT * FROM wear_logs ORDER BY wornAtEpochMillis DESC")
    suspend fun getWearLogsOnce(): List<WearLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWearLog(log: WearLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWearLogs(logs: List<WearLogEntity>)

    // Laundry Batches
    @Query("SELECT * FROM laundry_batches ORDER BY updatedAt DESC")
    fun observeLaundryBatches(): Flow<List<LaundryBatchEntity>>

    @Query("SELECT * FROM laundry_batches WHERE id = :id LIMIT 1")
    suspend fun getLaundryBatchById(id: String): LaundryBatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLaundryBatch(batch: LaundryBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLaundryBatches(batches: List<LaundryBatchEntity>)

    @Query("DELETE FROM laundry_batches WHERE id = :id")
    suspend fun deleteLaundryBatch(id: String)

    // Item Status History
    @Query("SELECT * FROM item_status_history WHERE clothingItemId = :itemId ORDER BY timestamp DESC")
    fun observeStatusHistoryForItem(itemId: String): Flow<List<ItemStatusHistoryEntity>>

    @Query("SELECT * FROM item_status_history ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentStatusHistory(): Flow<List<ItemStatusHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatusHistory(entry: ItemStatusHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatusHistories(entries: List<ItemStatusHistoryEntity>)

    // Calendar Events & Reservations
    @Query("SELECT * FROM calendar_events WHERE syncState != 'PENDING_DELETE' ORDER BY dateEpochDay ASC, createdAt ASC")
    fun observeCalendarEvents(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE syncState != 'PENDING_DELETE' ORDER BY dateEpochDay ASC")
    suspend fun getCalendarEventsOnce(): List<CalendarEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarEvent(event: CalendarEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendarEvents(events: List<CalendarEventEntity>)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteCalendarEvent(id: String)

    @Query("SELECT * FROM outfit_reservations ORDER BY dateEpochDay ASC")
    fun observeReservations(): Flow<List<OutfitReservationEntity>>

    @Query("SELECT * FROM outfit_reservations WHERE dateEpochDay = :epochDay")
    suspend fun getReservationsForDayOnce(epochDay: Long): List<OutfitReservationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReservation(reservation: OutfitReservationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReservations(reservations: List<OutfitReservationEntity>)

    @Query("DELETE FROM outfit_reservations WHERE id = :id")
    suspend fun deleteReservation(id: String)

    // Care Instructions
    @Query("SELECT * FROM care_instructions ORDER BY title ASC")
    fun observeCareInstructions(): Flow<List<CareInstructionEntity>>

    @Query("SELECT COUNT(*) FROM care_instructions")
    suspend fun countCareInstructions(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCareInstructions(list: List<CareInstructionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCareInstruction(instruction: CareInstructionEntity)

    // Preferences
    @Query("SELECT * FROM user_preferences WHERE id = 'default' LIMIT 1")
    fun observePreferences(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE id = 'default' LIMIT 1")
    suspend fun getPreferencesOnce(): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(prefs: UserPreferencesEntity)

    // Full local wipe (Data deletion privacy requirement)
    @Query("DELETE FROM outfit_items")
    suspend fun clearOutfitItems()

    @Query("DELETE FROM outfits")
    suspend fun clearOutfits()

    @Query("DELETE FROM outfit_reservations")
    suspend fun clearReservations()

    @Query("DELETE FROM calendar_events")
    suspend fun clearCalendarEvents()

    @Query("DELETE FROM wear_logs")
    suspend fun clearWearLogs()

    @Query("DELETE FROM wear_logs WHERE id LIKE 'sample_log_%' OR notes LIKE '%[Sample Data]%'")
    suspend fun clearSampleWearLogs()

    @Query("DELETE FROM item_status_history")
    suspend fun clearStatusHistory()

    @Query("DELETE FROM item_status_history WHERE id LIKE 'sample_hist_%' OR clothingItemId LIKE 'sample_item_%'")
    suspend fun clearSampleStatusHistory()

    @Query("DELETE FROM laundry_batches")
    suspend fun clearLaundryBatches()

    @Query("DELETE FROM clothing_items")
    suspend fun clearClothingItems()

    @Query("DELETE FROM categories WHERE isCustom = 1")
    suspend fun clearCustomCategories()
}
