package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.CalendarEventEntity
import com.example.data.local.ClothingItemEntity
import com.example.data.local.OutfitEntity
import com.example.data.local.WardrobeDao
import com.example.data.local.WearLogEntity
import com.example.data.model.ClothingStatus
import com.example.data.model.FormalityLevel
import com.example.data.model.SyncState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

data class SyncSummary(
    val pushedItems: Int,
    val pulledItems: Int,
    val pushedOutfits: Int,
    val pulledOutfits: Int,
    val syncedAtEpochMillis: Long,
)

class FirestoreSyncService(
    context: Context,
    private val dao: WardrobeDao,
) {
    // Always initialize Firestore with the provisioned named database ID.
    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        )
    }

    private val auth: FirebaseAuth
        get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to synchronize with Cloud Firestore.")

    suspend fun syncAll(): Result<SyncSummary> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val itemsPath = "users/$uid/clothing_items"
        val outfitsPath = "users/$uid/outfits"
        val eventsPath = "users/$uid/calendar_events"
        val wearLogsPath = "users/$uid/wear_logs"

        var pushedItems = 0
        var pulledItems = 0
        var pushedOutfits = 0
        var pulledOutfits = 0

        return try {
            // 1. Push pending deletes
            val pendingDeletes = dao.getPendingDeleteItems()
            for (item in pendingDeletes) {
                val docPath = "$itemsPath/${item.id}"
                try {
                    db.collection("users").document(uid)
                        .collection("clothing_items").document(item.id)
                        .delete()
                        .await()
                    dao.hardDeleteItem(item.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, docPath)
                    throw e
                }
            }

            // 2. Push pending clothing item upserts
            val pendingItems = dao.getPendingUpsertItems()
            for (item in pendingItems) {
                val docRef = db.collection("users").document(uid)
                    .collection("clothing_items").document(item.id)
                val existingSnap = docRef.get().await()
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to item.name.take(120),
                    "categoryGroup" to item.categoryGroup,
                    "subcategory" to item.subcategory.take(60),
                    "quantity" to item.quantity.coerceIn(1, 999).toLong(),
                    "color" to item.color.take(40),
                    "brand" to item.brand.take(60),
                    "size" to item.size.take(30),
                    "fabric" to item.fabric.take(60),
                    "price" to item.price,
                    "status" to item.status,
                    "formality" to item.formality,
                    "storageLocation" to item.storageLocation.take(80),
                    "wearCount" to item.wearCount.toLong(),
                    "laundryCount" to item.laundryCount.toLong(),
                    "favorite" to item.isFavorite,
                    "archived" to item.isArchived,
                    "careInstructions" to item.careInstructions.take(240),
                    "notes" to item.notes.take(500),
                    "updatedAtMillis" to item.updatedAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }.toMutableMap()

                try {
                    if (existingSnap.exists()) {
                        docRef.update(payload as Map<String, Any>).await()
                    } else {
                        payload["createdAt"] = FieldValue.serverTimestamp()
                        docRef.set(payload).await()
                    }
                    dao.markItemSyncState(item.id, SyncState.SYNCED.name)
                    pushedItems++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, docRef.path)
                    throw e
                }
            }

            // 3. Pull remote clothing items (conflict resolution: latest updatedAtMillis wins)
            val remoteItemsSnap = try {
                db.collection("users").document(uid)
                    .collection("clothing_items")
                    .get()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, itemsPath)
                throw e
            }

            val localById = dao.getAllItemsOnce().associateBy { it.id }
            val toUpsertLocal = mutableListOf<ClothingItemEntity>()
            for (doc in remoteItemsSnap.documents) {
                val remoteUpdated = (doc.get("updatedAtMillis") as? Number)?.toLong() ?: 0L
                val local = localById[doc.id]
                if (local == null || remoteUpdated > local.updatedAt) {
                    toUpsertLocal.add(documentToClothingItem(doc, local))
                    pulledItems++
                }
            }
            if (toUpsertLocal.isNotEmpty()) {
                dao.upsertItems(toUpsertLocal)
            }

            // 4. Push & pull outfits
            val pendingOutfits = dao.getPendingUpsertOutfits()
            for (outfit in pendingOutfits) {
                val docRef = db.collection("users").document(uid)
                    .collection("outfits").document(outfit.id)
                val existingSnap = docRef.get().await()
                val itemIds = dao.getOutfitItemsOnce(outfit.id).map { it.clothingItemId }.take(20)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to outfit.name.take(100),
                    "occasion" to outfit.occasion.take(50),
                    "formality" to outfit.formality,
                    "tagsCsv" to outfit.tagsCsv.take(200),
                    "favorite" to outfit.isFavorite,
                    "wearCount" to outfit.wearCount.toLong(),
                    "itemIds" to itemIds,
                    "notes" to outfit.notes.take(400),
                    "updatedAtMillis" to outfit.updatedAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (existingSnap.exists()) {
                    docRef.update(payload).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload).await()
                }
                dao.markOutfitSyncState(outfit.id, SyncState.SYNCED.name)
                pushedOutfits++
            }

            val remoteOutfitsSnap = try {
                db.collection("users").document(uid).collection("outfits").get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, outfitsPath)
                throw e
            }
            val localOutfitsById = dao.getAllOutfitsOnce().associateBy { it.id }
            for (doc in remoteOutfitsSnap.documents) {
                val remoteUpdated = (doc.get("updatedAtMillis") as? Number)?.toLong() ?: 0L
                val local = localOutfitsById[doc.id]
                if (local == null || remoteUpdated > local.updatedAt) {
                    dao.upsertOutfit(
                        OutfitEntity(
                            id = doc.id,
                            name = doc.getString("name").orEmpty().ifBlank { "Untitled Outfit" },
                            occasion = doc.getString("occasion").orEmpty().ifBlank { "Casual" },
                            formality = FormalityLevel.fromRaw(doc.getString("formality")).name,
                            tagsCsv = doc.getString("tagsCsv").orEmpty(),
                            isFavorite = doc.getBoolean("favorite") ?: false,
                            wearCount = (doc.get("wearCount") as? Number)?.toInt() ?: 0,
                            notes = doc.getString("notes").orEmpty(),
                            updatedAt = remoteUpdated,
                            syncState = SyncState.SYNCED.name,
                        ),
                    )
                    pulledOutfits++
                }
            }

            // 5. Push calendar events (best-effort metadata sync)
            val events = dao.getCalendarEventsOnce().filter { it.syncState == SyncState.PENDING_UPSERT.name }
            for (event in events) {
                val docRef = db.collection("users").document(uid)
                    .collection("calendar_events").document(event.id)
                val existingSnap = docRef.get().await()
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to event.title.take(100),
                    "dateEpochDay" to event.dateEpochDay,
                    "timeLabel" to event.timeLabel.take(30),
                    "occasion" to event.occasion.take(50),
                    "notes" to event.notes.take(400),
                    "updatedAtMillis" to event.updatedAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (existingSnap.exists()) {
                    docRef.update(payload).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload).await()
                }
                dao.upsertCalendarEvent(event.copy(syncState = SyncState.SYNCED.name))
            }

            // 6. Push immutable wear logs
            val logs = dao.getWearLogsOnce().filter { it.syncState == SyncState.PENDING_UPSERT.name }
            for (log in logs) {
                val docRef = db.collection("users").document(uid)
                    .collection("wear_logs").document(log.id)
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "dateEpochDay" to log.dateEpochDay,
                        "wornAtEpochMillis" to log.wornAtEpochMillis,
                        "outfitNameSnapshot" to (log.outfitNameSnapshot ?: ""),
                        "itemNamesSnapshotCsv" to log.itemNamesSnapshotCsv.take(600),
                        "occasion" to log.occasion.take(60),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                    docRef.set(payload).await()
                    dao.insertWearLog(log.copy(syncState = SyncState.SYNCED.name))
                }
            }

            val now = System.currentTimeMillis()
            val prefs = dao.getPreferencesOnce()
            if (prefs != null) {
                dao.upsertPreferences(prefs.copy(lastSyncedAtEpochMillis = now, cloudSyncEnabled = true))
            }

            // Touch user profile doc safely
            val userDoc = db.collection("users").document(uid)
            val userSnap = userDoc.get().await()
            val userName = auth.currentUser?.displayName.orEmpty().ifBlank { "Wardrobe User" }
            if (!userSnap.exists()) {
                userDoc.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to userName.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                userDoc.update(
                    mapOf(
                        "displayName" to userName.take(80),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }

            Result.success(
                SyncSummary(
                    pushedItems = pushedItems,
                    pulledItems = pulledItems,
                    pushedOutfits = pushedOutfits,
                    pulledOutfits = pulledOutfits,
                    syncedAtEpochMillis = now,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$itemsPath / $eventsPath / $wearLogsPath")
            Result.failure(Exception(e.localizedMessage ?: "Cloud sync failed."))
        }
    }

    private fun documentToClothingItem(
        doc: DocumentSnapshot,
        existingLocal: ClothingItemEntity?,
    ): ClothingItemEntity {
        val rawStatus = doc.getString("status")
        val rawFormality = doc.getString("formality")
        return ClothingItemEntity(
            id = doc.id,
            name = doc.getString("name").orEmpty().ifBlank { "Garment" },
            imagePath = existingLocal?.imagePath, // Photos remain private locally unless Storage is enabled.
            categoryGroup = doc.getString("categoryGroup").orEmpty().ifBlank { "OTHER" },
            subcategory = doc.getString("subcategory").orEmpty().ifBlank { "Other" },
            quantity = (doc.get("quantity") as? Number)?.toInt() ?: 1,
            color = doc.getString("color").orEmpty(),
            brand = doc.getString("brand").orEmpty(),
            size = doc.getString("size").orEmpty(),
            fabric = doc.getString("fabric").orEmpty(),
            price = (doc.get("price") as? Number)?.toDouble(),
            status = ClothingStatus.fromRaw(rawStatus).name,
            formality = FormalityLevel.fromRaw(rawFormality).name,
            storageLocation = doc.getString("storageLocation").orEmpty(),
            wearCount = (doc.get("wearCount") as? Number)?.toInt() ?: 0,
            laundryCount = (doc.get("laundryCount") as? Number)?.toInt() ?: 0,
            isFavorite = doc.getBoolean("favorite") ?: false,
            isArchived = doc.getBoolean("archived") ?: false,
            careInstructions = doc.getString("careInstructions").orEmpty(),
            notes = doc.getString("notes").orEmpty(),
            createdAt = existingLocal?.createdAt ?: System.currentTimeMillis(),
            updatedAt = (doc.get("updatedAtMillis") as? Number)?.toLong() ?: System.currentTimeMillis(),
            syncState = SyncState.SYNCED.name,
        )
    }
}
