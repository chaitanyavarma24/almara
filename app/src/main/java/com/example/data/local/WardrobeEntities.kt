package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ClothingStatus
import com.example.data.model.FormalityLevel
import com.example.data.model.SyncState
import java.util.UUID

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val displayName: String = "",
    val email: String = "",
    val isGoogleLinked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val groupName: String,
    val subcategoryName: String,
    val requiresPhoto: Boolean = true,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(
    tableName = "clothing_items",
    indices = [
        Index("categoryGroup"),
        Index("status"),
        Index("isFavorite"),
        Index("updatedAt"),
    ],
)
data class ClothingItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val imagePath: String? = null,
    val cloudImageRef: String? = null,
    val sourceUrl: String? = null,
    val categoryGroup: String,
    val subcategory: String,
    val quantity: Int = 1,
    val color: String = "",
    val brand: String = "",
    val size: String = "",
    val fabric: String = "",
    val purchaseDateEpochMillis: Long? = null,
    val price: Double? = null,
    val status: String = ClothingStatus.AVAILABLE.name,
    val formality: String = FormalityLevel.CASUAL.name,
    val storageLocation: String = "",
    val lastWornEpochMillis: Long? = null,
    val wearCount: Int = 0,
    val laundryCount: Int = 0,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val careInstructions: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(tableName = "outfits")
data class OutfitEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val occasion: String = "Casual",
    val formality: String = FormalityLevel.CASUAL.name,
    val tagsCsv: String = "",
    val isFavorite: Boolean = false,
    val wearCount: Int = 0,
    val lastWornEpochMillis: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(
    tableName = "outfit_items",
    primaryKeys = ["outfitId", "clothingItemId"],
    foreignKeys = [
        ForeignKey(
            entity = OutfitEntity::class,
            parentColumns = ["id"],
            childColumns = ["outfitId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ClothingItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["clothingItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("clothingItemId")],
)
data class OutfitItemEntity(
    val outfitId: String,
    val clothingItemId: String,
    val slotRole: String,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "wear_logs",
    indices = [Index("dateEpochDay"), Index("wornAtEpochMillis")],
)
data class WearLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateEpochDay: Long,
    val wornAtEpochMillis: Long = System.currentTimeMillis(),
    val outfitId: String? = null,
    val outfitNameSnapshot: String? = null,
    val itemIdsCsv: String,
    val itemNamesSnapshotCsv: String,
    val itemCategoriesSnapshotCsv: String,
    val occasion: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(tableName = "laundry_batches")
data class LaundryBatchEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String,
    val currentStage: String = ClothingStatus.LAUNDRY_BASKET.name,
    val itemCount: Int = 0,
    val careNote: String = "",
    val washedAtEpochMillis: Long? = null,
    val driedAtEpochMillis: Long? = null,
    val ironedAtEpochMillis: Long? = null,
    val completedAtEpochMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(
    tableName = "item_status_history",
    indices = [Index("clothingItemId"), Index("timestamp")],
)
data class ItemStatusHistoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val clothingItemId: String,
    val clothingItemNameSnapshot: String,
    val fromStatus: String,
    val toStatus: String,
    val batchId: String? = null,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(
    tableName = "calendar_events",
    indices = [Index("dateEpochDay")],
)
data class CalendarEventEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dateEpochDay: Long,
    val timeLabel: String = "",
    val occasion: String = "General",
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(
    tableName = "outfit_reservations",
    indices = [Index("dateEpochDay"), Index("eventId")],
)
data class OutfitReservationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val eventId: String? = null,
    val dateEpochDay: Long,
    val primaryOutfitId: String? = null,
    val alternativeOutfitId: String? = null,
    val actualOutfitId: String? = null,
    val reservedItemIdsCsv: String = "",
    val actualItemIdsCsv: String = "",
    val status: String = "PLANNED",
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: String = SyncState.PENDING_UPSERT.name,
)

@Entity(tableName = "care_instructions")
data class CareInstructionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val washMode: String,
    val dryMode: String,
    val ironMode: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: String = "default",
    val themeMode: String = "DARK",
    val notificationsEnabled: Boolean = false,
    val eventRemindersEnabled: Boolean = true,
    val laundryRemindersEnabled: Boolean = true,
    val ironingRemindersEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = false,
    val lastSyncedAtEpochMillis: Long? = null,
    val likedStyleTagsCsv: String = "",
    val rejectedStyleTagsCsv: String = "",
    val likedOutfitSummaryCsv: String = "",
    val rejectedOutfitSummaryCsv: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)
