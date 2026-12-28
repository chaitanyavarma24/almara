package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ClothingItemEntity
import com.example.data.model.CategoryGroup
import com.example.data.model.FormalityLevel
import com.example.data.model.SmartOutfitSuggestion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GarmentAiAnalysis(
    val name: String,
    val categoryGroup: String,
    val subcategory: String,
    val color: String,
    val fabric: String,
    val formality: String,
    val careInstructions: String,
)

data class StylistAiResponse(
    val replyText: String,
    val suggestions: List<SmartOutfitSuggestion>,
)

class GeminiAiService {
    private val garmentAnalysisSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Concise descriptive garment name, 2-5 words"),
            "categoryGroup" to Schema.enumeration(
                values = CategoryGroup.entries.map { it.name },
                description = "Top-level category group",
            ),
            "subcategory" to Schema.string(description = "Specific garment subcategory like Shirts, Jeans, Sneakers"),
            "color" to Schema.string(description = "Primary color name"),
            "fabric" to Schema.string(description = "Likely fabric material if visible, or empty string"),
            "formality" to Schema.enumeration(
                values = FormalityLevel.entries.map { it.name },
                description = "Formality classification",
            ),
            "careInstructions" to Schema.string(description = "Short recommended laundry care note"),
        ),
    )

    private val stylistSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Helpful stylist explanation tailored to the user question"),
            "outfits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short outfit name"),
                        "occasion" to Schema.string(description = "Best occasion"),
                        "reasoning" to Schema.string(description = "Why these available items work together"),
                        "itemIds" to Schema.array(
                            items = Schema.string(),
                            description = "Exact IDs from the provided AVAILABLE garments list only",
                        ),
                    ),
                ),
                description = "Up to 3 outfit suggestions using strictly available item IDs",
            ),
        ),
    )

    private fun buildGarmentModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = garmentAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are Wardrobe OS garment classifier. Analyze clothing photos or product hints accurately. " +
                        "Never invent brand names or prices. Return concise, practical fields.",
                )
            },
        )

    private fun buildStylistModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = stylistSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are the WARDROBE OS personal stylist. Recommend outfits strictly using the exact item IDs " +
                        "supplied in the AVAILABLE inventory JSON. Never recommend unavailable, reserved, or laundry items. " +
                        "Consider color harmony, formality, wear recency, and user preferences.",
                )
            },
        )

    private val primaryGarmentModel by lazy {
        buildGarmentModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackGarmentModel by lazy {
        buildGarmentModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryStylistModel by lazy {
        buildStylistModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackStylistModel by lazy {
        buildStylistModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeGarment(
        bitmap: Bitmap?,
        hintTitle: String = "",
    ): Result<GarmentAiAnalysis> {
        return try {
            val scaled = bitmap?.let { scaleForAi(it, 768) }
            val prompt = content {
                if (scaled != null) {
                    image(scaled)
                }
                text(
                    buildString {
                        append("Identify this clothing item and suggest structured wardrobe attributes.")
                        if (hintTitle.isNotBlank()) {
                            append(" Product title hint: ").append(hintTitle.take(120))
                        }
                    },
                )
            }
            val jsonString = runWithFallback(primaryGarmentModel, fallbackGarmentModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }
            val obj = JSONObject(jsonString)
            Result.success(
                GarmentAiAnalysis(
                    name = obj.optString("name", "").trim(),
                    categoryGroup = obj.optString("categoryGroup", CategoryGroup.TOPS.name),
                    subcategory = obj.optString("subcategory", "Shirts"),
                    color = obj.optString("color", ""),
                    fabric = obj.optString("fabric", ""),
                    formality = obj.optString("formality", FormalityLevel.CASUAL.name),
                    careInstructions = obj.optString("careInstructions", ""),
                ),
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Garment analysis timed out", e)
            Result.failure(Exception("AI analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Garment analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI garment recognition failed."))
        }
    }

    suspend fun askStylist(
        question: String,
        availableItems: List<ClothingItemEntity>,
        likedHints: String,
        rejectedHints: String,
        onPartialUpdate: (String) -> Unit = {},
    ): Result<StylistAiResponse> {
        if (availableItems.isEmpty()) {
            return Result.failure(
                IllegalStateException("No available clean garments found. Add clothes or mark laundry items ready first."),
            )
        }

        val validIdSet = availableItems.map { it.id }.toSet()
        val inventorySummary = availableItems.take(60).joinToString("\n") { item ->
            val lastWornDays = item.lastWornEpochMillis?.let {
                ((System.currentTimeMillis() - it) / 86_400_000L).coerceAtLeast(0L)
            }?.let { "${it}d ago" } ?: "never"
            "- id=${item.id} | name=${item.name} | group=${item.categoryGroup}/${item.subcategory} | color=${item.color} | formality=${item.formality} | wears=${item.wearCount} | lastWorn=$lastWornDays"
        }

        val prompt = buildString {
            appendLine("User request: $question")
            appendLine()
            appendLine("AVAILABLE CLEAN & UNRESERVED GARMENTS (use ONLY these IDs):")
            appendLine(inventorySummary)
            if (likedHints.isNotBlank()) {
                appendLine()
                appendLine("User previously liked patterns: $likedHints")
            }
            if (rejectedHints.isNotBlank()) {
                appendLine("User previously rejected patterns: $rejectedHints")
            }
            appendLine()
            appendLine("Return a crisp summary and up to 3 complete outfit combinations referencing ONLY valid IDs above.")
        }

        return try {
            val jsonString = runWithFallback(primaryStylistModel, fallbackStylistModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialUpdate("Drafting outfit combinations from ${availableItems.size} available pieces...")
                    }
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI Stylist returned an empty response."))
            }
            val root = JSONObject(jsonString)
            val summary = root.optString("summary", "")
            val outfitsArray = root.optJSONArray("outfits")
            val parsed = mutableListOf<SmartOutfitSuggestion>()
            if (outfitsArray != null) {
                for (i in 0 until outfitsArray.length()) {
                    val o = outfitsArray.optJSONObject(i) ?: continue
                    val idsJson = o.optJSONArray("itemIds")
                    val ids = mutableListOf<String>()
                    if (idsJson != null) {
                        for (j in 0 until idsJson.length()) {
                            val id = idsJson.optString(j)
                            if (id in validIdSet && id !in ids) ids.add(id)
                        }
                    }
                    if (ids.isNotEmpty()) {
                        parsed.add(
                            SmartOutfitSuggestion(
                                id = UUID.randomUUID().toString(),
                                title = o.optString("title", "Look ${i + 1}"),
                                occasion = o.optString("occasion", "Daily"),
                                reasoning = o.optString("reasoning", ""),
                                itemIds = ids,
                                score = 95 - (i * 4),
                                isAiGenerated = true,
                            ),
                        )
                    }
                }
            }
            Result.success(StylistAiResponse(replyText = summary, suggestions = parsed))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Stylist timed out", e)
            Result.failure(Exception("AI Stylist timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Stylist failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI Stylist failed."))
        }
    }

    private fun scaleForAi(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}
