package com.example.data.model

enum class ClothingStatus(
    val label: String,
    val isAvailableForWear: Boolean,
    val isInLaundryFlow: Boolean,
) {
    AVAILABLE("Available", true, false),
    RESERVED("Reserved", false, false),
    WORN("Worn", false, false),
    LAUNDRY_BASKET("Laundry basket", false, true),
    WASHING("Washing", false, true),
    DRYING("Drying", false, true),
    IRONING("Ironing", false, true),
    READY_TO_STORE("Ready to store", false, true),
    DAMAGED("Damaged", false, false),
    ARCHIVED("Archived", false, false);

    companion object {
        fun fromRaw(raw: String?): ClothingStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE

        val laundryStatuses: List<ClothingStatus> =
            entries.filter { it.isInLaundryFlow }
    }
}

enum class CategoryGroup(val label: String, val sortOrder: Int) {
    TOPS("Tops", 0),
    BOTTOMS("Bottoms", 1),
    INNERWEAR("Innerwear", 2),
    ESSENTIALS("Essentials", 3),
    OTHER("Other", 4);

    companion object {
        fun fromRaw(raw: String?): CategoryGroup =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class OutfitSlot(val label: String) {
    TOP("Top"),
    BOTTOM("Bottom"),
    FOOTWEAR("Footwear"),
    ACCESSORY("Accessory"),
    OUTERWEAR("Outerwear"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): OutfitSlot =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun inferFromGroup(group: String, subcategory: String): OutfitSlot {
            val sub = subcategory.lowercase()
            return when {
                sub.contains("footwear") || sub.contains("shoe") || sub.contains("sneaker") || sub.contains("boot") -> FOOTWEAR
                sub.contains("accessor") || sub.contains("watch") || sub.contains("belt") || sub.contains("tie") -> ACCESSORY
                sub.contains("jacket") || sub.contains("hoodie") || sub.contains("sweater") || sub.contains("coat") -> OUTERWEAR
                group == CategoryGroup.TOPS.name -> TOP
                group == CategoryGroup.BOTTOMS.name -> BOTTOM
                else -> OTHER
            }
        }
    }
}

enum class FormalityLevel(val label: String, val weight: Int) {
    LOUNGE("Lounge", 1),
    CASUAL("Casual", 2),
    SMART_CASUAL("Smart casual", 3),
    BUSINESS("Business", 4),
    FORMAL("Formal", 5),
    ATHLETIC("Athletic", 1),
    TRADITIONAL("Traditional", 4);

    companion object {
        fun fromRaw(raw: String?): FormalityLevel =
            entries.firstOrNull { it.name == raw } ?: CASUAL
    }
}

enum class SyncState {
    PENDING_UPSERT,
    SYNCED,
    PENDING_DELETE;

    companion object {
        fun fromRaw(raw: String?): SyncState =
            entries.firstOrNull { it.name == raw } ?: PENDING_UPSERT
    }
}

data class AddGarmentDraft(
    val id: String? = null,
    val name: String = "",
    val categoryGroup: String = CategoryGroup.TOPS.name,
    val subcategory: String = "Shirts",
    val quantity: Int = 1,
    val color: String = "",
    val brand: String = "",
    val size: String = "",
    val fabric: String = "",
    val purchaseDateEpochMillis: Long? = null,
    val price: Double? = null,
    val storageLocation: String = "",
    val careInstructions: String = "",
    val notes: String = "",
    val imagePath: String? = null,
    val sourceUrl: String? = null,
    val formality: String = FormalityLevel.CASUAL.name,
    val isFavorite: Boolean = false,
)

data class SmartOutfitSuggestion(
    val id: String,
    val title: String,
    val occasion: String,
    val reasoning: String,
    val itemIds: List<String>,
    val score: Int,
    val isAiGenerated: Boolean = false,
)

data class ClothingColorSwatch(
    val name: String,
    val hex: Long,
)

object WardrobeColorPalette {
    val swatches = listOf(
        ClothingColorSwatch("Black", 0xFF14171A),
        ClothingColorSwatch("Charcoal", 0xFF3A414A),
        ClothingColorSwatch("Grey", 0xFF838C96),
        ClothingColorSwatch("White", 0xFFF2F4F7),
        ClothingColorSwatch("Off-White", 0xFFE6E2D8),
        ClothingColorSwatch("Navy", 0xFF1D2D44),
        ClothingColorSwatch("Blue", 0xFF3E6A8F),
        ClothingColorSwatch("Silver-Blue", 0xFF8FAFC7),
        ClothingColorSwatch("Olive", 0xFF4F5D4E),
        ClothingColorSwatch("Beige", 0xFFC6B8A3),
        ClothingColorSwatch("Brown", 0xFF5D4638),
        ClothingColorSwatch("Burgundy", 0xFF6B2D38),
    )

    fun hexForName(name: String): Long {
        val normalized = name.trim().lowercase()
        return swatches.firstOrNull { it.name.lowercase() == normalized }?.hex
            ?: swatches.firstOrNull { normalized.contains(it.name.lowercase()) }?.hex
            ?: 0xFF6B7785
    }
}
