package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.core.content.edit
import com.example.data.auth.FirebaseAuthManager
import com.example.data.local.AppNotificationDao
import com.example.data.local.ListingDao
import com.example.data.local.ListingEntity
import com.example.util.NotificationEligibilityFilter
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Data Transfer Object for storing saved schemes and scholarships in Cloud Firestore.
 */
@Keep
@IgnoreExtraProperties
data class SavedListingFirestoreDto(
    val listingId: String = "",
    val userId: String = "",
    val title: String = "",
    val titleHi: String = "",
    val category: String = "", // SCHEME, SCHOLARSHIP, EXAM
    val state: String = "",
    val educationLevel: String = "",
    val deadlineDate: String = "",
    val officialLink: String = "",
    val sourceName: String = "",
    @get:PropertyName("isSaved")
    @PropertyName("isSaved")
    val isSaved: Boolean = true,
    val savedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long = System.currentTimeMillis()
)

/**
 * Represents the current synchronization state between local Room and remote Firestore.
 */
sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    data class Success(
        val syncedCount: Int,
        val lastSyncedAt: Long = System.currentTimeMillis()
    ) : SyncState()
    data class Error(
        val message: String,
        val isConfigMissing: Boolean = false
    ) : SyncState()
}

sealed interface CloudWriteResult {
    data object Success : CloudWriteResult
    data class RequiresAdminAuth(val currentEmail: String?) : CloudWriteResult
    data class Failure(val message: String, val isPermissionDenied: Boolean = false) : CloudWriteResult
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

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

/**
 * Awaiting helper for Google Play Services Task without external dependency.
 */
suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) continuation.resume(result)
    }
    addOnFailureListener { exception ->
        if (continuation.isActive) continuation.resumeWithException(exception)
    }
    addOnCanceledListener {
        if (continuation.isActive) continuation.cancel()
    }
}

/**
 * Room-to-Firestore synchronization manager for listings and bookmarks.
 * Provides:
 * 1. Online Listings Sync: Real-time observation of online Firestore "listings" collection.
 * 2. Instant Push: When admin publishes a listing, it is written directly to Firestore.
 * 3. Cross-Device Notification: New cloud listings trigger local notifications on all devices.
 * 4. User Bookmark Sync: Two-way cloud backup of saved items.
 */
class FirestoreSyncManager(
    private val context: Context,
    private val listingDao: ListingDao
) {
    private val tag = "FirestoreSyncManager"

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private var listingsListenerRegistration: ListenerRegistration? = null
    private var deletedListingsListenerRegistration: ListenerRegistration? = null
    private var alertsListenerRegistration: ListenerRegistration? = null
    private val listenerStartTime = System.currentTimeMillis()
    private var isFirstListingsSync = true

    private val deletedPrefs = context.getSharedPreferences(
        PREFS_DELETED_LISTINGS,
        Context.MODE_PRIVATE
    )

    companion object {
        const val PREFS_DELETED_LISTINGS = "yuvapanel_deleted_listings_prefs"
        private const val KEY_DELETED_IDS = "permanently_deleted_listing_ids"
        private const val KEY_PENDING_CLOUD_DELETES = "pending_cloud_delete_ids"
        private const val KEY_KNOWN_CLOUD_IDS = "known_cloud_listing_ids"
        private const val KEY_CLOUD_SEEDED = "initial_cloud_seed_completed"

        /**
         * Persists a remote deletion tombstone (e.g. from FCM silent push) without
         * queuing it as a pending admin upload delete.
         */
        fun markRemoteDeletedInPrefs(context: Context, listingId: String) {
            if (listingId.isBlank()) return
            val prefs = context.applicationContext.getSharedPreferences(
                PREFS_DELETED_LISTINGS,
                Context.MODE_PRIVATE
            )
            synchronized(prefs) {
                val deleted = (prefs.getStringSet(KEY_DELETED_IDS, emptySet()) ?: emptySet()).toMutableSet()
                deleted.add(listingId)

                val known = (prefs.getStringSet(KEY_KNOWN_CLOUD_IDS, emptySet()) ?: emptySet()).toMutableSet()
                known.remove(listingId)

                prefs.edit {
                    putStringSet(KEY_DELETED_IDS, deleted)
                    putStringSet(KEY_KNOWN_CLOUD_IDS, known)
                }
            }
        }
    }

    fun getDeletedListingIds(): Set<String> = synchronized(deletedPrefs) {
        (deletedPrefs.getStringSet(KEY_DELETED_IDS, emptySet()) ?: emptySet()).toSet()
    }

    fun getPendingCloudDeleteIds(): Set<String> = synchronized(deletedPrefs) {
        (deletedPrefs.getStringSet(KEY_PENDING_CLOUD_DELETES, emptySet()) ?: emptySet()).toSet()
    }

    fun markListingDeleted(listingId: String) {
        synchronized(deletedPrefs) {
            val deleted = (deletedPrefs.getStringSet(KEY_DELETED_IDS, emptySet()) ?: emptySet()).toMutableSet()
            deleted.add(listingId)

            val pending = (deletedPrefs.getStringSet(KEY_PENDING_CLOUD_DELETES, emptySet()) ?: emptySet()).toMutableSet()
            pending.add(listingId)

            val known = (deletedPrefs.getStringSet(KEY_KNOWN_CLOUD_IDS, emptySet()) ?: emptySet()).toMutableSet()
            known.remove(listingId)

            deletedPrefs.edit {
                putStringSet(KEY_DELETED_IDS, deleted)
                putStringSet(KEY_PENDING_CLOUD_DELETES, pending)
                putStringSet(KEY_KNOWN_CLOUD_IDS, known)
            }
        }
    }

    fun unmarkListingDeleted(listingId: String) {
        synchronized(deletedPrefs) {
            val deleted = (deletedPrefs.getStringSet(KEY_DELETED_IDS, emptySet()) ?: emptySet()).toMutableSet()
            deleted.remove(listingId)

            val pending = (deletedPrefs.getStringSet(KEY_PENDING_CLOUD_DELETES, emptySet()) ?: emptySet()).toMutableSet()
            pending.remove(listingId)

            deletedPrefs.edit {
                putStringSet(KEY_DELETED_IDS, deleted)
                putStringSet(KEY_PENDING_CLOUD_DELETES, pending)
            }
        }
    }

    private fun markRemoteListingDeleted(listingId: String) {
        if (listingId.isBlank()) return
        synchronized(deletedPrefs) {
            val deleted = (deletedPrefs.getStringSet(KEY_DELETED_IDS, emptySet()) ?: emptySet()).toMutableSet()
            deleted.add(listingId)

            val known = (deletedPrefs.getStringSet(KEY_KNOWN_CLOUD_IDS, emptySet()) ?: emptySet()).toMutableSet()
            known.remove(listingId)

            deletedPrefs.edit {
                putStringSet(KEY_DELETED_IDS, deleted)
                putStringSet(KEY_KNOWN_CLOUD_IDS, known)
            }
        }
    }

    private fun removePendingCloudDelete(listingId: String) {
        synchronized(deletedPrefs) {
            val pending = (deletedPrefs.getStringSet(KEY_PENDING_CLOUD_DELETES, emptySet()) ?: emptySet()).toMutableSet()
            if (pending.remove(listingId)) {
                deletedPrefs.edit { putStringSet(KEY_PENDING_CLOUD_DELETES, pending) }
            }
        }
    }

    private fun getKnownCloudIds(): Set<String> = synchronized(deletedPrefs) {
        (deletedPrefs.getStringSet(KEY_KNOWN_CLOUD_IDS, emptySet()) ?: emptySet()).toSet()
    }

    private fun setKnownCloudIds(ids: Set<String>) {
        synchronized(deletedPrefs) {
            deletedPrefs.edit { putStringSet(KEY_KNOWN_CLOUD_IDS, ids.toSet()) }
        }
    }

    /**
     * Obtains the FirebaseFirestore instance, checking configured database ID.
     */
    private fun getFirestore(): FirebaseFirestore? {
        return try {
            FirebaseApp.getInstance()
            val dbId = try {
                context.getString(com.example.R.string.firestore_database_id)
            } catch (e: Exception) {
                ""
            }
            if (dbId.isNotBlank()) {
                FirebaseFirestore.getInstance(dbId)
            } else {
                FirebaseFirestore.getInstance()
            }
        } catch (e: Exception) {
            Log.w(tag, "FirebaseApp is not initialized. Running in local-only mode: ${e.message}")
            null
        }
    }

    private fun checkVerifiedAdminAuth(): Pair<Boolean, String?> {
        val currentUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        } ?: return Pair(false, null)

        val email = currentUser.email?.trim()
        val isVerifiedAdmin = !email.isNullOrBlank() &&
            email.lowercase(Locale.ROOT) == FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL &&
            currentUser.isEmailVerified
        return Pair(isVerifiedAdmin, email)
    }

    private fun isPermissionDeniedError(error: Throwable): Boolean {
        val root = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return root?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    /**
     * Publishes a new or updated listing directly to Cloud Firestore (/listings/{id}).
     * Requires the authorized verified Admin Google account; returns a structured result.
     */
    suspend fun publishListingToCloud(listing: ListingEntity): CloudWriteResult = withContext(Dispatchers.IO) {
        unmarkListingDeleted(listing.id)
        val firestore = getFirestore()
            ?: return@withContext CloudWriteResult.Failure("Firebase is not initialized.")

        val (isAdmin, currentEmail) = checkVerifiedAdminAuth()
        if (!isAdmin) {
            return@withContext CloudWriteResult.RequiresAdminAuth(currentEmail)
        }

        val path = "listings/${listing.id}"
        try {
            val docRef = firestore.collection("listings").document(listing.id)
            val data = hashMapOf(
                "id" to listing.id,
                "title" to listing.title,
                "titleHi" to listing.titleHi,
                "description" to listing.description,
                "descriptionHi" to listing.descriptionHi,
                "category" to listing.category,
                "state" to listing.state,
                "educationLevel" to listing.educationLevel,
                "reservationCategory" to listing.reservationCategory,
                "gender" to listing.gender,
                "eligibilityCriteria" to listing.eligibilityCriteria,
                "eligibilityCriteriaHi" to listing.eligibilityCriteriaHi,
                "requiredDocuments" to listing.requiredDocuments,
                "requiredDocumentsHi" to listing.requiredDocumentsHi,
                "applicationProcess" to listing.applicationProcess,
                "applicationProcessHi" to listing.applicationProcessHi,
                "officialLink" to listing.officialLink,
                "sourceName" to listing.sourceName,
                "announcementDate" to listing.announcementDate,
                "deadlineDate" to listing.deadlineDate,
                "daysRemaining" to listing.daysRemaining,
                "isTrending" to listing.isTrending,
                "createdAt" to listing.createdAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(data, SetOptions.merge()).awaitTask()
            // Remove any prior deletion tombstone if this ID is re-published
            try {
                firestore.collection("deleted_listings").document(listing.id).delete().awaitTask()
            } catch (_: Exception) {
            }
            // Mark as already notified on this Admin device so Admin doesn't get alerted for own post
            NotificationEligibilityFilter.markListingNotified(context, listing.id)
            Log.d(tag, "Successfully published listing ${listing.id} to Cloud Firestore")
            CloudWriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            CloudWriteResult.Failure(
                message = e.localizedMessage ?: "Failed to publish listing to Cloud Firestore.",
                isPermissionDenied = isPermissionDeniedError(e)
            )
        }
    }

    /**
     * Permanently deletes a listing from Cloud Firestore (/listings/{id}), writes a cloud
     * deletion tombstone (/deleted_listings/{id}) for all user devices, and removes
     * any saved bookmark reference for the signed-in admin user.
     */
    suspend fun deleteListingFromCloud(listingId: String): CloudWriteResult = withContext(Dispatchers.IO) {
        markListingDeleted(listingId)
        NotificationEligibilityFilter.clearListingNotified(context, listingId)
        val firestore = getFirestore()
            ?: return@withContext CloudWriteResult.Failure("Firebase is not initialized.")

        val (isAdmin, currentEmail) = checkVerifiedAdminAuth()
        if (!isAdmin) {
            return@withContext CloudWriteResult.RequiresAdminAuth(currentEmail)
        }

        val path = "listings/$listingId"
        try {
            firestore.collection("listings").document(listingId).delete().awaitTask()
            val authUid = FirebaseAuth.getInstance().currentUser?.uid
            val tombstone = hashMapOf<String, Any>(
                "id" to listingId,
                "deletedAt" to FieldValue.serverTimestamp()
            )
            if (!authUid.isNullOrBlank()) {
                tombstone["deletedBy"] = authUid.take(128)
            }
            firestore.collection("deleted_listings").document(listingId).set(tombstone).awaitTask()
            removePendingCloudDelete(listingId)

            // Best-effort cleanup from current user's cloud saved bookmarks
            try {
                if (!authUid.isNullOrBlank()) {
                    firestore.collection("users")
                        .document(sanitizeUserId(authUid))
                        .collection("saved_items")
                        .document(listingId)
                        .delete()
                        .awaitTask()
                }
            } catch (_: Exception) {
            }

            Log.d(tag, "Successfully deleted listing $listingId and wrote tombstone in Cloud Firestore")
            CloudWriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            CloudWriteResult.Failure(
                message = e.localizedMessage ?: "Failed to delete listing from Cloud Firestore.",
                isPermissionDenied = isPermissionDeniedError(e)
            )
        }
    }

    /**
     * Attempts to flush any deletions that failed earlier due to offline state or unverified Admin session.
     */
    suspend fun flushPendingCloudDeletes() = withContext(Dispatchers.IO) {
        val pending = getPendingCloudDeleteIds()
        if (pending.isEmpty()) return@withContext
        if (!checkVerifiedAdminAuth().first) return@withContext
        val firestore = getFirestore() ?: return@withContext
        val authUid = FirebaseAuth.getInstance().currentUser?.uid

        for (id in pending) {
            val path = "listings/$id"
            try {
                firestore.collection("listings").document(id).delete().awaitTask()
                val tombstone = hashMapOf<String, Any>(
                    "id" to id,
                    "deletedAt" to FieldValue.serverTimestamp()
                )
                if (!authUid.isNullOrBlank()) {
                    tombstone["deletedBy"] = authUid.take(128)
                }
                firestore.collection("deleted_listings").document(id).set(tombstone).awaitTask()
                removePendingCloudDelete(id)
                NotificationEligibilityFilter.clearListingNotified(context, id)
                Log.d(tag, "Flushed pending cloud delete & tombstone for listing $id")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, path)
            }
        }
    }

    /**
     * Publishes a global broadcast notification to Cloud Firestore (/broadcast_alerts/{alertId}).
     */
    suspend fun publishBroadcastAlertToCloud(
        title: String,
        message: String,
        category: String,
        targetListingId: String? = null
    ): CloudWriteResult = withContext(Dispatchers.IO) {
        val firestore = getFirestore()
            ?: return@withContext CloudWriteResult.Failure("Firebase is not initialized.")

        val (isAdmin, currentEmail) = checkVerifiedAdminAuth()
        if (!isAdmin) {
            return@withContext CloudWriteResult.RequiresAdminAuth(currentEmail)
        }

        val alertId = "alert_${System.currentTimeMillis()}"
        val path = "broadcast_alerts/$alertId"
        try {
            val alertData = hashMapOf(
                "id" to alertId,
                "title" to title,
                "message" to message,
                "category" to category,
                "targetListingId" to (targetListingId ?: ""),
                "createdMillis" to System.currentTimeMillis(),
                "timestamp" to FieldValue.serverTimestamp()
            )
            firestore.collection("broadcast_alerts").document(alertId).set(alertData).awaitTask()
            Log.d(tag, "Successfully published broadcast alert $alertId to Firestore")
            CloudWriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            CloudWriteResult.Failure(
                message = e.localizedMessage ?: "Failed to publish broadcast alert.",
                isPermissionDenied = isPermissionDeniedError(e)
            )
        }
    }

    /**
     * Publishes an urgent deadline reminder alert specifically tied to a scheme or exam.
     */
    suspend fun publishDeadlineAlertToCloud(listing: ListingEntity): CloudWriteResult {
        val title = "⏰ अंतिम तिथि अनुस्मारक: ${listing.titleHi.ifBlank { listing.title }}"
        val message = "आवेदन की अंतिम तिथि ${listing.deadlineDate} है (${listing.daysRemaining} दिन शेष)। अभी विवरण देखें और समय पर आवेदन करें।"
        return publishBroadcastAlertToCloud(
            title = title,
            message = message,
            category = "DEADLINE",
            targetListingId = listing.id
        )
    }

    private suspend fun parseListingDocument(doc: DocumentSnapshot): ListingEntity? {
        val id = doc.getString("id") ?: doc.id
        val title = doc.getString("title") ?: ""
        if (id.isBlank() || title.isBlank()) return null

        val currentLocal = listingDao.getListingDirect(id)
        val isSaved = currentLocal?.isSaved ?: false

        val parsedDaysRemaining = (doc.get("daysRemaining") as? Number)?.toInt()
            ?: doc.getString("daysRemaining")?.toIntOrNull()
            ?: 30
        val parsedCreatedAt = (doc.get("createdAt") as? Number)?.toLong()
            ?: doc.getTimestamp("createdAt")?.toDate()?.time
            ?: System.currentTimeMillis()
        val parsedTrending = (doc.get("isTrending") as? Boolean) ?: false

        return ListingEntity(
            id = id,
            title = title,
            titleHi = doc.getString("titleHi") ?: title,
            description = doc.getString("description") ?: "",
            descriptionHi = doc.getString("descriptionHi") ?: "",
            category = doc.getString("category") ?: "SCHEME",
            state = doc.getString("state") ?: "All India",
            educationLevel = doc.getString("educationLevel") ?: "All",
            reservationCategory = doc.getString("reservationCategory") ?: "All",
            gender = doc.getString("gender") ?: "All",
            eligibilityCriteria = doc.getString("eligibilityCriteria") ?: "",
            eligibilityCriteriaHi = doc.getString("eligibilityCriteriaHi") ?: "",
            requiredDocuments = doc.getString("requiredDocuments") ?: "",
            requiredDocumentsHi = doc.getString("requiredDocumentsHi") ?: "",
            applicationProcess = doc.getString("applicationProcess") ?: "",
            applicationProcessHi = doc.getString("applicationProcessHi") ?: "",
            officialLink = doc.getString("officialLink") ?: "https://india.gov.in",
            sourceName = doc.getString("sourceName") ?: "Official Portal",
            announcementDate = doc.getString("announcementDate") ?: "",
            deadlineDate = doc.getString("deadlineDate") ?: "",
            daysRemaining = parsedDaysRemaining,
            isTrending = parsedTrending,
            isSaved = isSaved,
            createdAt = parsedCreatedAt
        )
    }

    /**
     * Fetches `/deleted_listings` tombstones once and purges all matching IDs (including starter
     * schemes) from local Room storage and notifications.
     */
    suspend fun reconcileCloudDeletionsOnce(appNotificationDao: AppNotificationDao? = null): Set<String> =
        withContext(Dispatchers.IO) {
            val firestore = getFirestore() ?: return@withContext emptySet()
            try {
                val snapshot = firestore.collection("deleted_listings").get().awaitTask()
                val removedIds = mutableSetOf<String>()
                for (doc in snapshot.documents) {
                    val id = (doc.getString("id") ?: doc.id).trim()
                    if (id.isNotBlank()) {
                        removedIds.add(id)
                        markRemoteListingDeleted(id)
                        listingDao.deleteById(id)
                        appNotificationDao?.deleteByTargetListingId(id)
                        NotificationEligibilityFilter.clearListingNotified(context, id)
                    }
                }
                removedIds
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(tag, "Cloud deletion tombstone reconcile note: ${e.message}")
                emptySet()
            }
        }

    /**
     * One-shot sync executed by background WorkManager to pull new listings and cloud deletions
     * even while the app UI is closed. Returns newly discovered unseen listings eligible for alert.
     */
    suspend fun syncOneShotFromCloud(appNotificationDao: AppNotificationDao? = null): List<ListingEntity> =
        withContext(Dispatchers.IO) {
            val firestore = getFirestore() ?: return@withContext emptyList()
            try {
                val firstSeenAt = NotificationEligibilityFilter.getOrInitFirstSeenAt(context)
                flushPendingCloudDeletes()
                val remoteDeletedIds = reconcileCloudDeletionsOnce(appNotificationDao)

                val snapshot = firestore.collection("listings").get().awaitTask()
                val pendingDeletes = getPendingCloudDeleteIds()
                val localDeletedIds = getDeletedListingIds()
                val allDeletedIds = remoteDeletedIds + localDeletedIds + pendingDeletes
                val existingIds = listingDao.getAllIds().toSet()
                val previouslyKnownIds = getKnownCloudIds()

                val currentCloudIds = mutableSetOf<String>()
                val newlyDetectedListings = mutableListOf<ListingEntity>()

                for (doc in snapshot.documents) {
                    val listing = parseListingDocument(doc) ?: continue
                    val id = listing.id
                    if (allDeletedIds.contains(id)) {
                        listingDao.deleteById(id)
                        appNotificationDao?.deleteByTargetListingId(id)
                        continue
                    }

                    currentCloudIds.add(id)
                    val isUnseen = !existingIds.contains(id) &&
                        !NotificationEligibilityFilter.hasAlreadyNotified(context, id) &&
                        (previouslyKnownIds.isNotEmpty() || listing.createdAt > firstSeenAt)

                    listingDao.insert(listing)

                    if (isUnseen) {
                        newlyDetectedListings.add(listing)
                    }
                }

                if (!snapshot.metadata.isFromCache) {
                    val removedFromCloud = (previouslyKnownIds - currentCloudIds) + remoteDeletedIds
                    for (removedId in removedFromCloud) {
                        listingDao.deleteById(removedId)
                        appNotificationDao?.deleteByTargetListingId(removedId)
                        NotificationEligibilityFilter.clearListingNotified(context, removedId)
                    }
                    setKnownCloudIds(currentCloudIds - pendingDeletes - remoteDeletedIds)
                }

                newlyDetectedListings.take(5)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(tag, "One-shot background cloud sync note: ${e.message}")
                emptyList()
            }
        }

    /**
     * Starts real-time observation of Firestore `/listings`, `/deleted_listings`, and `/broadcast_alerts`.
     * Automatically pulls cloud updates, purges deleted items across devices, and notifies when a new listing is published by Admin.
     */
    fun startRealtimeSync(
        onNewListingAlert: (ListingEntity) -> Unit,
        onBroadcastAlert: (title: String, message: String, category: String, targetListingId: String?) -> Unit,
        onListingsRemoved: ((List<String>) -> Unit)? = null
    ) {
        val firestore = getFirestore() ?: return
        val firstSeenAt = NotificationEligibilityFilter.getOrInitFirstSeenAt(context)

        // 0. Listen to /deleted_listings tombstones for instant cross-device removal of starter & CMS listings
        if (deletedListingsListenerRegistration == null) {
            deletedListingsListenerRegistration = firestore.collection("deleted_listings")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "deleted_listings")
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                            try {
                                val removedIds = mutableListOf<String>()
                                for (doc in snapshot.documents) {
                                    val id = (doc.getString("id") ?: doc.id).trim()
                                    if (id.isNotBlank()) {
                                        markRemoteListingDeleted(id)
                                        listingDao.deleteById(id)
                                        NotificationEligibilityFilter.clearListingNotified(context, id)
                                        removedIds.add(id)
                                    }
                                }
                                if (removedIds.isNotEmpty()) {
                                    onListingsRemoved?.invoke(removedIds)
                                }
                            } catch (e: Exception) {
                                Log.w(tag, "Notice processing deleted_listings: ${e.message}")
                            }
                        }
                    }
                }
        }

        // 1. Listen to /listings collection
        if (listingsListenerRegistration == null) {
            listingsListenerRegistration = firestore.collection("listings")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "listings")
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                            try {
                                // Flush any pending cloud deletes first if now authenticated/online
                                flushPendingCloudDeletes()

                                val pendingDeletes = getPendingCloudDeleteIds()
                                val allDeletedIds = getDeletedListingIds() + pendingDeletes
                                val existingIds = listingDao.getAllIds().toSet()
                                val previouslyKnownIds = getKnownCloudIds()
                                val wasFirstSync = isFirstListingsSync

                                // Handle explicit REMOVED changes from Firestore
                                val explicitRemovedIds = mutableListOf<String>()
                                for (change in snapshot.documentChanges) {
                                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                        val removedId = change.document.getString("id") ?: change.document.id
                                        listingDao.deleteById(removedId)
                                        NotificationEligibilityFilter.clearListingNotified(context, removedId)
                                        explicitRemovedIds.add(removedId)
                                        Log.d(tag, "Removed listing $removedId locally due to Firestore deletion")
                                    }
                                }
                                if (explicitRemovedIds.isNotEmpty()) {
                                    onListingsRemoved?.invoke(explicitRemovedIds)
                                }

                                val currentCloudIds = mutableSetOf<String>()
                                val newlyDetectedListings = mutableListOf<ListingEntity>()

                                for (doc in snapshot.documents) {
                                    val listing = parseListingDocument(doc) ?: continue
                                    val id = listing.id
                                    currentCloudIds.add(id)

                                    // Never resurrect a listing that is tombstoned/pending deletion
                                    if (allDeletedIds.contains(id)) {
                                        listingDao.deleteById(id)
                                        continue
                                    }

                                    val isNewItem = !existingIds.contains(id) &&
                                        !NotificationEligibilityFilter.hasAlreadyNotified(context, id) &&
                                        (!wasFirstSync || previouslyKnownIds.isNotEmpty() || listing.createdAt > firstSeenAt)

                                    // Upsert into local Room database
                                    listingDao.insert(listing)

                                    if (isNewItem) {
                                        newlyDetectedListings.add(listing)
                                    }
                                }

                                // Notify user of newly published listings (cap burst to avoid spam)
                                if (newlyDetectedListings.isNotEmpty() && (!wasFirstSync || newlyDetectedListings.size <= 5)) {
                                    for (newListing in newlyDetectedListings) {
                                        Log.d(tag, "New listing arrived from Firestore: ${newListing.title}")
                                        onNewListingAlert(newListing)
                                    }
                                }

                                // Reconcile listings deleted from Firestore while app was closed
                                if (!snapshot.metadata.isFromCache) {
                                    val removedFromCloud = (previouslyKnownIds - currentCloudIds).toList()
                                    if (removedFromCloud.isNotEmpty()) {
                                        for (removedId in removedFromCloud) {
                                            listingDao.deleteById(removedId)
                                            NotificationEligibilityFilter.clearListingNotified(context, removedId)
                                            Log.d(tag, "Reconciled cloud-deleted listing $removedId from local Room DB")
                                        }
                                        onListingsRemoved?.invoke(removedFromCloud)
                                    }
                                    setKnownCloudIds(currentCloudIds - allDeletedIds)
                                }

                                isFirstListingsSync = false
                            } catch (e: Exception) {
                                Log.w(tag, "Notice processing cloud listings: ${e.message}")
                            }
                        }
                    }
                }
        }

        // 2. Listen to /broadcast_alerts collection
        if (alertsListenerRegistration == null) {
            alertsListenerRegistration = firestore.collection("broadcast_alerts")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "broadcast_alerts")
                        return@addSnapshotListener
                    }

                    if (snapshot != null) {
                        for (change in snapshot.documentChanges) {
                            if (change.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                                val doc = change.document
                                val title = doc.getString("title") ?: "📢 Notification"
                                val message = doc.getString("message") ?: ""
                                val createdMillis = doc.getLong("createdMillis")
                                    ?: doc.getTimestamp("timestamp")?.toDate()?.time
                                    ?: 0L
                                val isRecent = createdMillis >= (listenerStartTime - 5000L) || doc.metadata.hasPendingWrites()
                                if (message.isNotBlank() && isRecent) {
                                    val category = doc.getString("category") ?: "ALERT"
                                    val targetListingId = doc.getString("targetListingId")?.ifBlank { null }
                                    onBroadcastAlert(title, message, category, targetListingId)
                                }
                            }
                        }
                    }
                }
        }
    }

    /**
     * Seeds initial listings to Firestore once if cloud collection is currently empty
     * and initial seeding hasn't already occurred (respecting permanently deleted IDs).
     */
    suspend fun seedInitialListingsIfEmpty(initialListings: List<ListingEntity>) = withContext(Dispatchers.IO) {
        if (deletedPrefs.getBoolean(KEY_CLOUD_SEEDED, false)) return@withContext
        if (!checkVerifiedAdminAuth().first) return@withContext
        val firestore = getFirestore() ?: return@withContext
        try {
            val countSnapshot = firestore.collection("listings").limit(1).get().awaitTask()
            val deletedIds = getDeletedListingIds()
            val listingsToSeed = initialListings.filterNot { deletedIds.contains(it.id) }
            if (countSnapshot.isEmpty && listingsToSeed.isNotEmpty()) {
                Log.d(tag, "Cloud listings collection is empty. Seeding ${listingsToSeed.size} initial listings...")
                val batch = firestore.batch()
                for (listing in listingsToSeed) {
                    val docRef = firestore.collection("listings").document(listing.id)
                    val data = hashMapOf(
                        "id" to listing.id,
                        "title" to listing.title,
                        "titleHi" to listing.titleHi,
                        "description" to listing.description,
                        "descriptionHi" to listing.descriptionHi,
                        "category" to listing.category,
                        "state" to listing.state,
                        "educationLevel" to listing.educationLevel,
                        "reservationCategory" to listing.reservationCategory,
                        "gender" to listing.gender,
                        "eligibilityCriteria" to listing.eligibilityCriteria,
                        "eligibilityCriteriaHi" to listing.eligibilityCriteriaHi,
                        "requiredDocuments" to listing.requiredDocuments,
                        "requiredDocumentsHi" to listing.requiredDocumentsHi,
                        "applicationProcess" to listing.applicationProcess,
                        "applicationProcessHi" to listing.applicationProcessHi,
                        "officialLink" to listing.officialLink,
                        "sourceName" to listing.sourceName,
                        "announcementDate" to listing.announcementDate,
                        "deadlineDate" to listing.deadlineDate,
                        "daysRemaining" to listing.daysRemaining,
                        "isTrending" to listing.isTrending,
                        "createdAt" to listing.createdAt
                    )
                    batch.set(docRef, data, SetOptions.merge())
                }
                batch.commit().awaitTask()
                deletedPrefs.edit { putBoolean(KEY_CLOUD_SEEDED, true) }
                Log.d(tag, "Initial listings seeded to Cloud Firestore successfully")
            } else if (!countSnapshot.isEmpty) {
                deletedPrefs.edit { putBoolean(KEY_CLOUD_SEEDED, true) }
            }
        } catch (e: Exception) {
            Log.w(tag, "Seeding check/upload skipped: ${e.message}")
        }
    }

    /**
     * Synchronize a single bookmark action (save or unsave) between Room and Firestore.
     */
    suspend fun syncSingleItem(
        userId: String,
        listing: ListingEntity,
        isSaved: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val firestore = getFirestore() ?: run {
            _syncState.value = SyncState.Error(
                message = "Firebase not initialized. Saved locally in Room.",
                isConfigMissing = true
            )
            return@withContext false
        }

        val authUid = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (authUid.isNullOrBlank()) {
            // Unauthenticated sessions keep bookmarks locally in Room without hitting authenticated Firestore rules
            return@withContext false
        }

        val effectiveUserId = sanitizeUserId(authUid)
        val docRef = firestore
            .collection("users")
            .document(effectiveUserId)
            .collection("saved_items")
            .document(listing.id)

        try {
            if (isSaved) {
                val dto = SavedListingFirestoreDto(
                    listingId = listing.id,
                    userId = effectiveUserId,
                    title = listing.title,
                    titleHi = listing.titleHi,
                    category = listing.category,
                    state = listing.state,
                    educationLevel = listing.educationLevel,
                    deadlineDate = listing.deadlineDate,
                    officialLink = listing.officialLink,
                    sourceName = listing.sourceName,
                    isSaved = true,
                    savedAt = System.currentTimeMillis(),
                    lastSyncedAt = System.currentTimeMillis()
                )
                docRef.set(dto, SetOptions.merge()).awaitTask()
                Log.d(tag, "Successfully uploaded saved item ${listing.id} to Firestore")
            } else {
                docRef.delete().awaitTask()
                Log.d(tag, "Successfully removed item ${listing.id} from Firestore")
            }
            true
        } catch (e: Exception) {
            Log.w(tag, "Notice syncing single item ${listing.id} to Firestore: ${e.message}")
            _syncState.value = SyncState.Error(
                message = "Failed to sync ${listing.title} to Cloud: ${e.localizedMessage ?: "Unknown error"}"
            )
            false
        }
    }

    /**
     * Performs a two-way synchronization between Room and Firestore for saved bookmarks.
     */
    suspend fun performFullSync(userId: String): SyncState = withContext(Dispatchers.IO) {
        val firestore = getFirestore() ?: run {
            val state = SyncState.Error(
                message = "Cloud Firestore is not initialized.",
                isConfigMissing = true
            )
            _syncState.value = state
            return@withContext state
        }

        val authUid = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (authUid.isNullOrBlank()) {
            val state = SyncState.Idle
            _syncState.value = state
            return@withContext state
        }

        _syncState.value = SyncState.Syncing
        val effectiveUserId = sanitizeUserId(authUid)

        try {
            val userSavedCollection = firestore
                .collection("users")
                .document(effectiveUserId)
                .collection("saved_items")

            // 1. PUSH: Get all locally saved schemes and scholarships from Room
            val localSavedListings = listingDao.getSavedListingsDirect()
            var pushedCount = 0

            for (item in localSavedListings) {
                val dto = SavedListingFirestoreDto(
                    listingId = item.id,
                    userId = effectiveUserId,
                    title = item.title,
                    titleHi = item.titleHi,
                    category = item.category,
                    state = item.state,
                    educationLevel = item.educationLevel,
                    deadlineDate = item.deadlineDate,
                    officialLink = item.officialLink,
                    sourceName = item.sourceName,
                    isSaved = true,
                    savedAt = item.createdAt,
                    lastSyncedAt = System.currentTimeMillis()
                )
                userSavedCollection.document(item.id).set(dto, SetOptions.merge()).awaitTask()
                pushedCount++
            }

            // 2. PULL: Fetch saved items from Firestore
            val remoteSnapshot = userSavedCollection
                .whereEqualTo("isSaved", true)
                .get()
                .awaitTask()

            var pulledCount = 0
            for (doc in remoteSnapshot.documents) {
                val listingId = doc.getString("listingId") ?: doc.id
                val existing = listingDao.getListingDirect(listingId)
                if (existing != null) {
                    listingDao.updateSavedStatus(listingId, true)
                }
                pulledCount++
            }

            val totalSynced = maxOf(pushedCount, pulledCount)
            val successState = SyncState.Success(
                syncedCount = totalSynced,
                lastSyncedAt = System.currentTimeMillis()
            )
            _syncState.value = successState
            successState
        } catch (e: Exception) {
            Log.w(tag, "Full sync notice: ${e.message}")
            val errorState = SyncState.Error(
                message = "Sync notice: ${e.localizedMessage ?: "Network or permission fallback"}"
            )
            _syncState.value = errorState
            errorState
        }
    }

    /**
     * Permanently deletes the signed-in user's cloud saved items and user document from Firestore.
     */
    suspend fun deleteUserCloudData(): Result<Unit> = withContext(Dispatchers.IO) {
        val authUid = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (authUid.isNullOrBlank()) {
            _syncState.value = SyncState.Idle
            return@withContext Result.success(Unit)
        }

        val firestore = getFirestore() ?: run {
            _syncState.value = SyncState.Idle
            return@withContext Result.success(Unit)
        }

        val effectiveUserId = sanitizeUserId(authUid)
        val userDocRef = firestore.collection("users").document(effectiveUserId)

        try {
            val savedSnapshot = userDocRef.collection("saved_items").get().awaitTask()
            if (!savedSnapshot.isEmpty) {
                val batch = firestore.batch()
                for (doc in savedSnapshot.documents) {
                    batch.delete(doc.reference)
                }
                batch.commit().awaitTask()
            }
            userDocRef.delete().awaitTask()
            _syncState.value = SyncState.Idle
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$effectiveUserId")
            Result.failure(e)
        }
    }

    private fun sanitizeUserId(raw: String): String {
        val authUid = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        } catch (e: Exception) {
            null
        }
        if (!authUid.isNullOrBlank()) {
            return authUid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        }
        val trimmed = raw.trim()
        val sanitized = if (trimmed.isBlank()) {
            "guest_user_device"
        } else {
            trimmed.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        }
        return sanitized.ifBlank { "guest_user_device" }.take(100)
    }
}
