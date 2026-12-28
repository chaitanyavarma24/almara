package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CategoryGroup

@Database(
    entities = [
        UserEntity::class,
        CategoryEntity::class,
        ClothingItemEntity::class,
        OutfitEntity::class,
        OutfitItemEntity::class,
        WearLogEntity::class,
        LaundryBatchEntity::class,
        ItemStatusHistoryEntity::class,
        CalendarEventEntity::class,
        OutfitReservationEntity::class,
        CareInstructionEntity::class,
        UserPreferencesEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class WardrobeDatabase : RoomDatabase() {
    abstract fun wardrobeDao(): WardrobeDao

    companion object {
        @Volatile
        private var INSTANCE: WardrobeDatabase? = null

        fun getInstance(context: Context): WardrobeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WardrobeDatabase::class.java,
                    "wardrobe_os.db",
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }

        fun defaultCategories(): List<CategoryEntity> {
            val now = System.currentTimeMillis()
            val specs = listOf(
                Triple(CategoryGroup.TOPS.name, "Shirts", true),
                Triple(CategoryGroup.TOPS.name, "T-shirts", true),
                Triple(CategoryGroup.TOPS.name, "Polo shirts", true),
                Triple(CategoryGroup.TOPS.name, "Vests", true),
                Triple(CategoryGroup.BOTTOMS.name, "Jeans", true),
                Triple(CategoryGroup.BOTTOMS.name, "Trousers", true),
                Triple(CategoryGroup.BOTTOMS.name, "Shorts", true),
                Triple(CategoryGroup.BOTTOMS.name, "Joggers", true),
                Triple(CategoryGroup.INNERWEAR.name, "Underwear", false),
                Triple(CategoryGroup.INNERWEAR.name, "Undershirts", false),
                Triple(CategoryGroup.ESSENTIALS.name, "Socks", false),
                Triple(CategoryGroup.ESSENTIALS.name, "Handkerchiefs", false),
                Triple(CategoryGroup.OTHER.name, "Traditional wear", true),
                Triple(CategoryGroup.OTHER.name, "Jackets", true),
                Triple(CategoryGroup.OTHER.name, "Hoodies", true),
                Triple(CategoryGroup.OTHER.name, "Sweaters", true),
                Triple(CategoryGroup.OTHER.name, "Footwear", true),
                Triple(CategoryGroup.OTHER.name, "Accessories", true),
                Triple(CategoryGroup.OTHER.name, "Sleepwear", false),
                Triple(CategoryGroup.OTHER.name, "Sportswear", true),
            )
            return specs.mapIndexed { index, (group, sub, requiresPhoto) ->
                val slug = "${group}_${sub}".lowercase().replace("[^a-z0-9]+".toRegex(), "_")
                CategoryEntity(
                    id = "sys_$slug",
                    groupName = group,
                    subcategoryName = sub,
                    requiresPhoto = requiresPhoto,
                    isCustom = false,
                    sortOrder = index,
                    createdAt = now,
                    updatedAt = now,
                    syncState = "SYNCED",
                )
            }
        }

        fun defaultCareInstructions(): List<CareInstructionEntity> = listOf(
            CareInstructionEntity("care_cold_gentle", "Cold Gentle Cycle", "Machine cold 30°C", "Hang dry", "Low heat inside-out"),
            CareInstructionEntity("care_warm_standard", "Standard Cotton", "Machine warm 40°C", "Tumble low", "Medium steam iron"),
            CareInstructionEntity("care_delicate_hand", "Hand Wash Delicate", "Hand wash cold", "Dry flat", "No direct iron"),
            CareInstructionEntity("care_dry_clean", "Dry Clean Only", "Professional dry clean", "Air out on hanger", "Steam lightly"),
            CareInstructionEntity("care_darks_inside", "Dark Colors", "Cold wash inside-out", "Shade line dry", "Low heat"),
            CareInstructionEntity("care_activewear", "Technical Activewear", "Cold wash, no softener", "Air dry", "Do not iron"),
        )
    }
}
