package com.example.data.engine

import com.example.data.local.ClothingItemEntity
import com.example.data.model.CategoryGroup
import com.example.data.model.ClothingStatus
import com.example.data.model.FormalityLevel
import com.example.data.model.OutfitSlot
import com.example.data.model.SmartOutfitSuggestion
import java.util.UUID
import kotlin.math.abs

/**
 * Deterministic compatibility recommendation engine.
 * Evaluates strictly AVAILABLE & unreserved items for color harmony, formality alignment,
 * wear recency, and user preference feedback (never picks random combinations).
 */
object SmartOutfitEngine {
    private val neutralColors = setOf("black", "white", "off-white", "grey", "charcoal", "navy", "beige", "silver-blue")

    fun suggestCombinations(
        allItems: List<ClothingItemEntity>,
        reservedItemIds: Set<String> = emptySet(),
        preferredOccasion: String = "Daily",
        likedTags: Set<String> = emptySet(),
        rejectedTags: Set<String> = emptySet(),
        limit: Int = 3,
    ): List<SmartOutfitSuggestion> {
        val available = allItems.filter { item ->
            !item.isArchived &&
                ClothingStatus.fromRaw(item.status).isAvailableForWear &&
                item.id !in reservedItemIds &&
                item.categoryGroup != CategoryGroup.INNERWEAR.name &&
                item.categoryGroup != CategoryGroup.ESSENTIALS.name
        }
        val tops = available.filter {
            OutfitSlot.inferFromGroup(it.categoryGroup, it.subcategory) == OutfitSlot.TOP
        }
        val bottoms = available.filter {
            OutfitSlot.inferFromGroup(it.categoryGroup, it.subcategory) == OutfitSlot.BOTTOM
        }
        val footwear = available.filter {
            OutfitSlot.inferFromGroup(it.categoryGroup, it.subcategory) == OutfitSlot.FOOTWEAR
        }
        val outerwear = available.filter {
            OutfitSlot.inferFromGroup(it.categoryGroup, it.subcategory) == OutfitSlot.OUTERWEAR
        }

        if (tops.isEmpty() || bottoms.isEmpty()) return emptyList()

        val candidates = mutableListOf<SmartOutfitSuggestion>()
        for (top in tops) {
            for (bottom in bottoms) {
                var score = 55
                val reasons = mutableListOf<String>()

                val colorScore = scoreColorCompatibility(top.color, bottom.color)
                score += colorScore
                if (colorScore >= 18) reasons.add("balanced ${top.color.ifBlank { "tone" }} + ${bottom.color.ifBlank { "neutral" }} pairing")

                val fTop = FormalityLevel.fromRaw(top.formality)
                val fBot = FormalityLevel.fromRaw(bottom.formality)
                val formalityDiff = abs(fTop.weight - fBot.weight)
                when (formalityDiff) {
                    0 -> {
                        score += 20
                        reasons.add("matching ${fTop.label.lowercase()} formality")
                    }
                    1 -> score += 10
                    else -> score -= 18
                }

                // Prefer less-recently worn items to rotate the closet fairly
                val avgWears = (top.wearCount + bottom.wearCount) / 2
                if (avgWears <= 2) {
                    score += 8
                    reasons.add("fresh rotation")
                }

                // Apply user preference feedback
                val comboKey = "${top.color.lowercase()}_${bottom.color.lowercase()}"
                if (comboKey in likedTags || fTop.name.lowercase() in likedTags) score += 12
                if (comboKey in rejectedTags) score -= 25

                val items = mutableListOf(top.id, bottom.id)
                val bestShoe = footwear
                    .sortedBy { abs(FormalityLevel.fromRaw(it.formality).weight - fTop.weight) }
                    .firstOrNull()
                if (bestShoe != null) items.add(bestShoe.id)

                if (fTop == FormalityLevel.BUSINESS || fTop == FormalityLevel.FORMAL) {
                    outerwear.firstOrNull {
                        abs(FormalityLevel.fromRaw(it.formality).weight - fTop.weight) <= 1
                    }?.let { items.add(it.id) }
                }

                val occasionLabel = when {
                    fTop == FormalityLevel.FORMAL -> "Formal"
                    fTop == FormalityLevel.BUSINESS -> "Work / Business"
                    fTop == FormalityLevel.ATHLETIC -> "Athletic"
                    fTop == FormalityLevel.TRADITIONAL -> "Traditional"
                    else -> preferredOccasion
                }

                candidates.add(
                    SmartOutfitSuggestion(
                        id = UUID.randomUUID().toString(),
                        title = "${top.name.take(18)} & ${bottom.name.take(18)}",
                        occasion = occasionLabel,
                        reasoning = if (reasons.isNotEmpty()) {
                            "Chosen for ${reasons.joinToString(" and ")}."
                        } else {
                            "Compatible clean items ready to wear."
                        },
                        itemIds = items,
                        score = score.coerceIn(1, 100),
                        isAiGenerated = false,
                    ),
                )
            }
        }

        return candidates
            .sortedByDescending { it.score }
            .distinctBy { it.itemIds.take(2).sorted().joinToString("|") }
            .take(limit)
    }

    private fun scoreColorCompatibility(colorA: String, colorB: String): Int {
        val a = colorA.trim().lowercase()
        val b = colorB.trim().lowercase()
        if (a.isBlank() || b.isBlank()) return 10
        if (a == b) return 14 // intentional monochrome
        val aNeutral = neutralColors.any { a.contains(it) }
        val bNeutral = neutralColors.any { b.contains(it) }
        return when {
            aNeutral && bNeutral -> 20
            aNeutral || bNeutral -> 18
            (a.contains("navy") && b.contains("beige")) || (a.contains("beige") && b.contains("navy")) -> 20
            (a.contains("olive") && b.contains("brown")) || (a.contains("brown") && b.contains("olive")) -> 16
            else -> 6
        }
    }
}
