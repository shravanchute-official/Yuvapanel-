package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.example.data.auth.FirebaseAuthManager
import com.example.data.local.AppNotificationDao
import com.example.data.local.ListingDao
import com.example.data.local.ListingEntity
import com.example.util.NotificationEligibilityFilter
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Room-to-Firebase Realtime Database synchronization manager.
 * Provides:
 * 1. Real-time observation of `/listings`, `/deleted_listings`, and `/broadcast_alerts`.
 * 2. Instant Admin write & deletion tombstone sync across all connected devices.
 * 3. Cross-device notifications whenever a new listing or broadcast alert is published.
 * 4. Two-way per-user bookmark backup under `/users/{uid}/saved_items`.
 */
class RealtimeDatabaseSyncManager(
    private val context: Context,
    private val listingDao: ListingDao
) {
    private val tag = "RtdbSyncManager"

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private var listingsValueListener: ValueEventListener? = null
    private var deletedListingsValueListener: ValueEventListener? = null
    private var alertsChildListener: ChildEventListener? = null
    private val listenerStartTime = System.currentTimeMillis()
    private var isFirstListingsSync = true

    private val deletedPrefs = context.getSharedPreferences(
        FirestoreSyncManager.PREFS_DELETED_LISTINGS,
        Context.MODE_PRIVATE
    )

    companion object {
        private const val KEY_DELETED_IDS = "permanently_deleted_listing_ids"
        private const val KEY_PENDING_CLOUD_DELETES = "pending_cloud_delete_ids"
        private const val KEY_KNOWN_CLOUD_IDS = "known_cloud_listing_ids"
        private const val KEY_CLOUD_SEEDED = "initial_cloud_seed_completed"
        private val persistenceInitialized = AtomicBoolean(false)

        fun getDatabaseInstance(context: Context): FirebaseDatabase? {
            return try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    FirebaseApp.initializeApp(context)
                }
                val dbUrl = try {
                    context.getString(com.example.R.string.firebase_database_url).trim()
                } catch (_: Exception) {
                    ""
                }
                val db = if (dbUrl.isNotBlank()) {
                    FirebaseDatabase.getInstance(dbUrl)
                } else {
                    FirebaseDatabase.getInstance()
                }
                if (persistenceInitialized.compareAndSet(false, true)) {
                    try {
                        db.setPersistenceEnabled(true)
                    } catch (_: Exception) {
                        // Persistence already configured before first usage
                    }
                }
                db
            } catch (e: Exception) {
                Log.w("RtdbSyncManager", "Firebase Realtime Database unavailable: ${e.message}")
                null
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

    private fun getDatabase(): FirebaseDatabase? = getDatabaseInstance(context)

    private fun sanitizeKey(raw: String): String {
        return raw.trim().replace(Regex("[.#$\\[\\]/]"), "_").ifBlank { "default_key" }.take(128)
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
        val msg = error.message.orEmpty()
        return msg.contains("Permission denied", ignoreCase = true) ||
            msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
            (error as? DatabaseException)?.message?.contains("Permission denied", ignoreCase = true) == true
    }

    private fun listingToMap(listing: ListingEntity): HashMap<String, Any> = hashMapOf(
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
        "updatedAt" to ServerValue.TIMESTAMP
    )

    private fun DataSnapshot.stringOrNull(key: String): String? {
        val value = child(key).value ?: return null
        return value.toString().takeIf { it.isNotBlank() }
    }

    private suspend fun parseListingSnapshot(snap: DataSnapshot): ListingEntity? {
        val id = snap.stringOrNull("id") ?: snap.key ?: return null
        val title = snap.stringOrNull("title") ?: return null

        val currentLocal = listingDao.getListingDirect(id)
        val isSaved = currentLocal?.isSaved ?: false

        val parsedDaysRemaining = (snap.child("daysRemaining").value as? Number)?.toInt()
            ?: snap.stringOrNull("daysRemaining")?.toIntOrNull()
            ?: 30
        val parsedCreatedAt = (snap.child("createdAt").value as? Number)?.toLong()
            ?: System.currentTimeMillis()
        val parsedTrending = (snap.child("isTrending").value as? Boolean) ?: false

        return ListingEntity(
            id = id,
            title = title,
            titleHi = snap.stringOrNull("titleHi") ?: title,
            description = snap.stringOrNull("description") ?: "",
            descriptionHi = snap.stringOrNull("descriptionHi") ?: "",
            category = snap.stringOrNull("category") ?: "SCHEME",
            state = snap.stringOrNull("state") ?: "All India",
            educationLevel = snap.stringOrNull("educationLevel") ?: "All",
            reservationCategory = snap.stringOrNull("reservationCategory") ?: "All",
            gender = snap.stringOrNull("gender") ?: "All",
            eligibilityCriteria = snap.stringOrNull("eligibilityCriteria") ?: "",
            eligibilityCriteriaHi = snap.stringOrNull("eligibilityCriteriaHi") ?: "",
            requiredDocuments = snap.stringOrNull("requiredDocuments") ?: "",
            requiredDocumentsHi = snap.stringOrNull("requiredDocumentsHi") ?: "",
            applicationProcess = snap.stringOrNull("applicationProcess") ?: "",
            applicationProcessHi = snap.stringOrNull("applicationProcessHi") ?: "",
            officialLink = snap.stringOrNull("officialLink") ?: "https://india.gov.in",
            sourceName = snap.stringOrNull("sourceName") ?: "Official Portal",
            announcementDate = snap.stringOrNull("announcementDate") ?: "",
            deadlineDate = snap.stringOrNull("deadlineDate") ?: "",
            daysRemaining = parsedDaysRemaining,
            isTrending = parsedTrending,
            isSaved = isSaved,
            createdAt = parsedCreatedAt
        )
    }

    suspend fun publishListingToCloud(listing: ListingEntity): CloudWriteResult = withContext(Dispatchers.IO) {
        unmarkListingDeleted(listing.id)
        val db = getDatabase()
            ?: return@withContext CloudWriteResult.Failure("Firebase Realtime Database is not initialized.")

        val (isAdmin, currentEmail) = checkVerifiedAdminAuth()
        if (!isAdmin) {
            return@withContext CloudWriteResult.RequiresAdminAuth(currentEmail)
        }

        val key = sanitizeKey(listing.id)
        try {
            db.reference.child("listings").child(key).setValue(listingToMap(listing)).awaitTask()
            try {
                db.reference.child("deleted_listings").child(key).removeValue().awaitTask()
            } catch (_: Exception) {
            }
            NotificationEligibilityFilter.markListingNotified(context, listing.id)
            Log.d(tag, "Published listing ${listing.id} to Firebase Realtime Database")
            CloudWriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed publishing listing ${listing.id} to RTDB", e)
            CloudWriteResult.Failure(
                message = e.localizedMessage ?: "Failed to publish listing to Realtime Database.",
                isPermissionDenied = isPermissionDeniedError(e)
            )
        }
    }

    suspend fun deleteListingFromCloud(listingId: String): CloudWriteResult = withContext(Dispatchers.IO) {
        markListingDeleted(listingId)
        NotificationEligibilityFilter.clearListingNotified(context, listingId)
        val db = getDatabase()
            ?: return@withContext CloudWriteResult.Failure("Firebase Realtime Database is not initialized.")

        val (isAdmin, currentEmail) = checkVerifiedAdminAuth()
        if (!isAdmin) {
            return@withContext CloudWriteResult.RequiresAdminAuth(currentEmail)
        }

        val key = sanitizeKey(listingId)
        try {
            db.reference.child("listings").child(key).removeValue().awaitTask()
            val authUid = FirebaseAuth.getInstance().currentUser?.uid
            val tombstone = hashMapOf<String, Any>(
                "id" to listingId,
                "deletedAt" to ServerValue.TIMESTAMP
            )
            if (!authUid.isNullOrBlank()) {
                tombstone["deletedBy"] = authUid.take(128)
            }
            db.reference.child("deleted_listings").child(key).setValue(tombstone).awaitTask()
            removePendingCloudDelete(listingId)

            try {
                if (!authUid.isNullOrBlank()) {
                    db.reference.child("users")
                        .child(sanitizeUserId(authUid))
                        .child("saved_items")
                        .child(key)
                        .removeValue()
                        .awaitTask()
                }
            } catch (_: Exception) {
            }

            Log.d(tag, "Deleted listing $listingId and wrote tombstone in Realtime Database")
            CloudWriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed deleting listing $listingId from RTDB", e)
            CloudWriteResult.Failure(
                message = e.localizedMessage ?: "Failed to delete listing from Realtime Database.",
                isPermissionDenied = isPermissionDeniedError(e)
            )
        }
    }

    suspend fun flushPendingCloudDeletes() = withContext(Dispatchers.IO) {
        val pending = getPendingCloudDeleteIds()
        if (pending.isEmpty()) return@withContext
        if (!checkVerifiedAdminAuth().first) return@withContext
        val db = getDatabase() ?: return@withContext
        val authUid = FirebaseAuth.getInstance().currentUser?.uid

        for (id in pending) {
            val key = sanitizeKey(id)
            try {
                db.reference.child("listings").child(key).removeValue().awaitTask()
                val tombstone = hashMapOf<String, Any>(
                    "id" to id,
                    "deletedAt" to ServerValue.TIMESTAMP
                )
                if (!authUid.isNullOrBlank()) {
                    tombstone["deletedBy"] = authUid.take(128)
                }
                db.reference.child("deleted_listings").child(key).setValue(tombstone).awaitTask()
                removePendingCloudDelete(id)
                NotificationEligibilityFilter.clearListingNotified(context, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(tag, "Flush delete notice for $id: ${e.message}")
            }
        }
    }

    suspend fun publishBroadcastAlertToCloud(
        title: String,
        message: String,
        category: String,
        targetListingId: String? = null
    ): CloudWriteResult = withContext(Dispatchers.IO) {
        val db = getDatabase()
            ?: return@withContext CloudWriteResult.Failure("Firebase Realtime Database is not initialized.")

        val (isAdmin, currentEmail) = checkVerifiedAdminAuth()
        if (!isAdmin) {
            return@withContext CloudWriteResult.RequiresAdminAuth(currentEmail)
        }

        val alertId = "alert_${System.currentTimeMillis()}"
        try {
            val alertData = hashMapOf<String, Any>(
                "id" to alertId,
                "title" to title,
                "message" to message,
                "category" to category,
                "targetListingId" to (targetListingId ?: ""),
                "createdMillis" to System.currentTimeMillis(),
                "timestamp" to ServerValue.TIMESTAMP
            )
            db.reference.child("broadcast_alerts").child(alertId).setValue(alertData).awaitTask()
            Log.d(tag, "Published broadcast alert $alertId to Realtime Database")
            CloudWriteResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed publishing broadcast alert to RTDB", e)
            CloudWriteResult.Failure(
                message = e.localizedMessage ?: "Failed to publish broadcast alert.",
                isPermissionDenied = isPermissionDeniedError(e)
            )
        }
    }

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

    suspend fun reconcileCloudDeletionsOnce(appNotificationDao: AppNotificationDao? = null): Set<String> =
        withContext(Dispatchers.IO) {
            val db = getDatabase() ?: return@withContext emptySet()
            try {
                val snapshot = db.reference.child("deleted_listings").get().awaitTask()
                val removedIds = mutableSetOf<String>()
                for (child in snapshot.children) {
                    val id = (child.stringOrNull("id") ?: child.key ?: "").trim()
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
                Log.w(tag, "RTDB deletion tombstone reconcile note: ${e.message}")
                emptySet()
            }
        }

    suspend fun syncOneShotFromCloud(appNotificationDao: AppNotificationDao? = null): List<ListingEntity> =
        withContext(Dispatchers.IO) {
            val db = getDatabase() ?: return@withContext emptyList()
            try {
                val firstSeenAt = NotificationEligibilityFilter.getOrInitFirstSeenAt(context)
                flushPendingCloudDeletes()
                val remoteDeletedIds = reconcileCloudDeletionsOnce(appNotificationDao)

                val snapshot = db.reference.child("listings").get().awaitTask()
                val pendingDeletes = getPendingCloudDeleteIds()
                val localDeletedIds = getDeletedListingIds()
                val allDeletedIds = remoteDeletedIds + localDeletedIds + pendingDeletes
                val existingIds = listingDao.getAllIds().toSet()
                val previouslyKnownIds = getKnownCloudIds()

                val currentCloudIds = mutableSetOf<String>()
                val newlyDetectedListings = mutableListOf<ListingEntity>()

                for (child in snapshot.children) {
                    val listing = parseListingSnapshot(child) ?: continue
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

                val removedFromCloud = (previouslyKnownIds - currentCloudIds) + remoteDeletedIds
                for (removedId in removedFromCloud) {
                    listingDao.deleteById(removedId)
                    appNotificationDao?.deleteByTargetListingId(removedId)
                    NotificationEligibilityFilter.clearListingNotified(context, removedId)
                }
                setKnownCloudIds(currentCloudIds - pendingDeletes - remoteDeletedIds)

                newlyDetectedListings.take(5)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(tag, "One-shot RTDB sync note: ${e.message}")
                emptyList()
            }
        }

    fun startRealtimeSync(
        onNewListingAlert: (ListingEntity) -> Unit,
        onBroadcastAlert: (title: String, message: String, category: String, targetListingId: String?) -> Unit,
        onListingsRemoved: ((List<String>) -> Unit)? = null
    ) {
        val db = getDatabase() ?: return
        val firstSeenAt = NotificationEligibilityFilter.getOrInitFirstSeenAt(context)

        // 0. Observe /deleted_listings tombstones
        if (deletedListingsValueListener == null) {
            val ref = db.reference.child("deleted_listings")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val removedIds = mutableListOf<String>()
                            for (child in snapshot.children) {
                                val id = (child.stringOrNull("id") ?: child.key ?: "").trim()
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
                            Log.w(tag, "Notice processing RTDB deleted_listings: ${e.message}")
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(tag, "RTDB deleted_listings listener cancelled: ${error.message}")
                }
            }
            deletedListingsValueListener = listener
            ref.addValueEventListener(listener)
        }

        // 1. Observe /listings
        if (listingsValueListener == null) {
            val ref = db.reference.child("listings")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            flushPendingCloudDeletes()

                            val pendingDeletes = getPendingCloudDeleteIds()
                            val allDeletedIds = getDeletedListingIds() + pendingDeletes
                            val existingIds = listingDao.getAllIds().toSet()
                            val previouslyKnownIds = getKnownCloudIds()
                            val wasFirstSync = isFirstListingsSync

                            val currentCloudIds = mutableSetOf<String>()
                            val newlyDetectedListings = mutableListOf<ListingEntity>()

                            for (child in snapshot.children) {
                                val listing = parseListingSnapshot(child) ?: continue
                                val id = listing.id
                                currentCloudIds.add(id)

                                if (allDeletedIds.contains(id)) {
                                    listingDao.deleteById(id)
                                    continue
                                }

                                val isNewItem = !existingIds.contains(id) &&
                                    !NotificationEligibilityFilter.hasAlreadyNotified(context, id) &&
                                    (!wasFirstSync || previouslyKnownIds.isNotEmpty() || listing.createdAt > firstSeenAt)

                                listingDao.insert(listing)

                                if (isNewItem) {
                                    newlyDetectedListings.add(listing)
                                }
                            }

                            if (newlyDetectedListings.isNotEmpty() && (!wasFirstSync || newlyDetectedListings.size <= 5)) {
                                for (newListing in newlyDetectedListings) {
                                    Log.d(tag, "New listing arrived from Realtime Database: ${newListing.title}")
                                    onNewListingAlert(newListing)
                                }
                            }

                            val removedFromCloud = (previouslyKnownIds - currentCloudIds).toList()
                            if (removedFromCloud.isNotEmpty()) {
                                for (removedId in removedFromCloud) {
                                    listingDao.deleteById(removedId)
                                    NotificationEligibilityFilter.clearListingNotified(context, removedId)
                                }
                                onListingsRemoved?.invoke(removedFromCloud)
                            }
                            setKnownCloudIds(currentCloudIds - allDeletedIds)

                            isFirstListingsSync = false
                        } catch (e: Exception) {
                            Log.w(tag, "Notice processing RTDB listings: ${e.message}")
                        }
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e(tag, "RTDB listings listener cancelled: ${error.message}")
                    if (error.code == DatabaseError.PERMISSION_DENIED) {
                        _syncState.value = SyncState.Error(
                            message = "Realtime Database permission denied (${error.message}). Publish database.rules.json or unenforce App Check."
                        )
                    }
                }
            }
            listingsValueListener = listener
            ref.addValueEventListener(listener)
        }

        // 2. Observe /broadcast_alerts
        if (alertsChildListener == null) {
            val ref = db.reference.child("broadcast_alerts")
            val listener = object : ChildEventListener {
                override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                    val title = snapshot.stringOrNull("title") ?: "📢 Notification"
                    val message = snapshot.stringOrNull("message") ?: return
                    val createdMillis = (snapshot.child("createdMillis").value as? Number)?.toLong()
                        ?: (snapshot.child("timestamp").value as? Number)?.toLong()
                        ?: 0L
                    val isRecent = createdMillis >= (listenerStartTime - 5000L)
                    if (isRecent) {
                        val category = snapshot.stringOrNull("category") ?: "ALERT"
                        val targetListingId = snapshot.stringOrNull("targetListingId")
                        onBroadcastAlert(title, message, category, targetListingId)
                    }
                }

                override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) = Unit
                override fun onChildRemoved(snapshot: DataSnapshot) = Unit
                override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
                override fun onCancelled(error: DatabaseError) {
                    Log.e(tag, "RTDB broadcast_alerts listener cancelled: ${error.message}")
                }
            }
            alertsChildListener = listener
            ref.addChildEventListener(listener)
        }
    }

    suspend fun seedInitialListingsIfEmpty(initialListings: List<ListingEntity>) = withContext(Dispatchers.IO) {
        if (deletedPrefs.getBoolean(KEY_CLOUD_SEEDED, false)) return@withContext
        if (!checkVerifiedAdminAuth().first) return@withContext
        val db = getDatabase() ?: return@withContext
        try {
            val existingSnap = db.reference.child("listings").limitToFirst(1).get().awaitTask()
            val deletedIds = getDeletedListingIds()
            val listingsToSeed = initialListings.filterNot { deletedIds.contains(it.id) }
            if (!existingSnap.exists() && listingsToSeed.isNotEmpty()) {
                val updates = hashMapOf<String, Any>()
                for (listing in listingsToSeed) {
                    val key = sanitizeKey(listing.id)
                    updates[key] = listingToMap(listing)
                }
                db.reference.child("listings").updateChildren(updates).awaitTask()
                deletedPrefs.edit { putBoolean(KEY_CLOUD_SEEDED, true) }
                Log.d(tag, "Initial listings seeded to Firebase Realtime Database")
            } else if (existingSnap.exists()) {
                deletedPrefs.edit { putBoolean(KEY_CLOUD_SEEDED, true) }
            }
        } catch (e: Exception) {
            Log.w(tag, "RTDB seeding skipped: ${e.message}")
        }
    }

    suspend fun syncSingleItem(
        userId: String,
        listing: ListingEntity,
        isSaved: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val db = getDatabase() ?: run {
            _syncState.value = SyncState.Error(
                message = "Firebase Realtime Database not initialized. Saved locally in Room.",
                isConfigMissing = true
            )
            return@withContext false
        }

        val authUid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (authUid.isNullOrBlank()) {
            return@withContext false
        }

        val effectiveUserId = sanitizeUserId(authUid)
        val itemRef = db.reference
            .child("users")
            .child(effectiveUserId)
            .child("saved_items")
            .child(sanitizeKey(listing.id))

        try {
            if (isSaved) {
                val data = hashMapOf<String, Any>(
                    "listingId" to listing.id,
                    "userId" to effectiveUserId,
                    "title" to listing.title,
                    "titleHi" to listing.titleHi,
                    "category" to listing.category,
                    "state" to listing.state,
                    "educationLevel" to listing.educationLevel,
                    "deadlineDate" to listing.deadlineDate,
                    "officialLink" to listing.officialLink,
                    "sourceName" to listing.sourceName,
                    "isSaved" to true,
                    "savedAt" to System.currentTimeMillis(),
                    "lastSyncedAt" to System.currentTimeMillis()
                )
                itemRef.setValue(data).awaitTask()
            } else {
                itemRef.removeValue().awaitTask()
            }
            true
        } catch (e: Exception) {
            Log.w(tag, "Notice syncing single item ${listing.id} to RTDB: ${e.message}")
            _syncState.value = SyncState.Error(
                message = "Failed to sync ${listing.title} to Cloud: ${e.localizedMessage ?: "Unknown error"}"
            )
            false
        }
    }

    suspend fun performFullSync(userId: String): SyncState = withContext(Dispatchers.IO) {
        val db = getDatabase() ?: run {
            val state = SyncState.Error(
                message = "Firebase Realtime Database is not initialized.",
                isConfigMissing = true
            )
            _syncState.value = state
            return@withContext state
        }

        val authUid = try {
            FirebaseAuth.getInstance().currentUser?.uid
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
            val savedRef = db.reference
                .child("users")
                .child(effectiveUserId)
                .child("saved_items")

            val localSavedListings = listingDao.getSavedListingsDirect()
            var pushedCount = 0
            for (item in localSavedListings) {
                val data = hashMapOf<String, Any>(
                    "listingId" to item.id,
                    "userId" to effectiveUserId,
                    "title" to item.title,
                    "titleHi" to item.titleHi,
                    "category" to item.category,
                    "state" to item.state,
                    "educationLevel" to item.educationLevel,
                    "deadlineDate" to item.deadlineDate,
                    "officialLink" to item.officialLink,
                    "sourceName" to item.sourceName,
                    "isSaved" to true,
                    "savedAt" to item.createdAt,
                    "lastSyncedAt" to System.currentTimeMillis()
                )
                savedRef.child(sanitizeKey(item.id)).setValue(data).awaitTask()
                pushedCount++
            }

            val remoteSnapshot = savedRef.get().awaitTask()
            var pulledCount = 0
            for (child in remoteSnapshot.children) {
                val savedFlag = child.child("isSaved").value as? Boolean ?: false
                if (!savedFlag) continue
                val listingId = child.stringOrNull("listingId") ?: child.key ?: continue
                if (listingDao.getListingDirect(listingId) != null) {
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
            Log.w(tag, "Full RTDB sync notice: ${e.message}")
            val errorState = SyncState.Error(
                message = "Sync notice: ${e.localizedMessage ?: "Network or permission fallback"}"
            )
            _syncState.value = errorState
            errorState
        }
    }

    suspend fun deleteUserCloudData(): Result<Unit> = withContext(Dispatchers.IO) {
        val authUid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (authUid.isNullOrBlank()) {
            _syncState.value = SyncState.Idle
            return@withContext Result.success(Unit)
        }

        val db = getDatabase() ?: run {
            _syncState.value = SyncState.Idle
            return@withContext Result.success(Unit)
        }

        val effectiveUserId = sanitizeUserId(authUid)
        try {
            db.reference.child("users").child(effectiveUserId).removeValue().awaitTask()
            _syncState.value = SyncState.Idle
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed deleting user cloud data from RTDB", e)
            Result.failure(e)
        }
    }

    private fun sanitizeUserId(raw: String): String {
        val authUid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (!authUid.isNullOrBlank()) {
            return authUid.replace(Regex("[^a-zA-Z0-9_\\-.]"), "_").take(100)
                .replace('.', '_')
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
