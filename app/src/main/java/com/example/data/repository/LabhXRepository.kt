package com.example.data.repository

import android.content.Context
import androidx.core.content.edit
import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.local.InitialData
import com.example.data.local.ListingEntity
import com.example.data.local.NotificationPrefEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserProfileEntity
import com.example.data.sync.CloudWriteResult
import com.example.data.sync.RealtimeDatabaseSyncManager
import com.example.data.sync.SyncState
import com.example.util.NotificationEligibilityFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class LabhXRepository(
    private val context: Context,
    private val database: AppDatabase
) {
    private val listingDao = database.listingDao()
    private val userProfileDao = database.userProfileDao()
    private val notificationPrefDao = database.notificationPrefDao()
    private val appNotificationDao = database.appNotificationDao()
    private val searchHistoryDao = database.searchHistoryDao()
    val syncManager = RealtimeDatabaseSyncManager(context, listingDao)
    private val seedPrefs = context.getSharedPreferences("yuvapanel_seed_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LOCAL_SEEDED = "initial_local_seed_completed_v1"
    }

    suspend fun initializeIfNeeded() = withContext(Dispatchers.IO) {
        // Pull remote deletion tombstones quickly before initial seed so deleted starter schemes stay absent
        withTimeoutOrNull(3500L) {
            syncManager.reconcileCloudDeletionsOnce(appNotificationDao)
        }

        val deletedIds = syncManager.getDeletedListingIds()
        val hasLocalSeeded = seedPrefs.getBoolean(KEY_LOCAL_SEEDED, false)

        if (!hasLocalSeeded && listingDao.getCount() == 0) {
            val initialListings = InitialData.getInitialListings().filterNot { deletedIds.contains(it.id) }
            if (initialListings.isNotEmpty()) {
                listingDao.insertAll(initialListings)
            }
            for (notification in InitialData.getInitialNotifications().filterNot {
                it.targetListingId != null && deletedIds.contains(it.targetListingId)
            }) {
                appNotificationDao.insert(notification)
            }
            seedPrefs.edit { putBoolean(KEY_LOCAL_SEEDED, true) }
        } else if (!hasLocalSeeded && listingDao.getCount() > 0) {
            seedPrefs.edit { putBoolean(KEY_LOCAL_SEEDED, true) }
        }

        if (userProfileDao.getProfileDirect() == null) {
            userProfileDao.saveProfile(UserProfileEntity())
        }
        if (notificationPrefDao.getPrefsDirect() == null) {
            notificationPrefDao.savePrefs(NotificationPrefEntity())
        }

        // Enforce permanent deletion locally for any previously deleted listing IDs
        for (deletedId in deletedIds) {
            listingDao.deleteById(deletedId)
            appNotificationDao.deleteByTargetListingId(deletedId)
        }

        // Flush any queued cloud deletions and perform one-time cloud seed if needed
        syncManager.flushPendingCloudDeletes()
        syncManager.seedInitialListingsIfEmpty(InitialData.getInitialListings())
    }

    fun startRealtimeOnlineSync(
        onNewListingAlert: (ListingEntity) -> Unit,
        onBroadcastAlert: (title: String, message: String, category: String, targetListingId: String?) -> Unit,
        onListingsRemoved: (List<String>) -> Unit = {}
    ) {
        syncManager.startRealtimeSync(
            onNewListingAlert = onNewListingAlert,
            onBroadcastAlert = onBroadcastAlert,
            onListingsRemoved = { removedIds ->
                CoroutineScope(Dispatchers.IO).launch {
                    for (id in removedIds) {
                        appNotificationDao.deleteByTargetListingId(id)
                    }
                }
                onListingsRemoved(removedIds)
            }
        )
    }

    val allListings: Flow<List<ListingEntity>> = listingDao.getAllListings()
    val savedListings: Flow<List<ListingEntity>> = listingDao.getSavedListings()
    val userProfile: Flow<UserProfileEntity?> = userProfileDao.getProfile()
    val notificationPrefs: Flow<NotificationPrefEntity?> = notificationPrefDao.getPrefs()
    val notifications: Flow<List<AppNotificationEntity>> = appNotificationDao.getAllNotifications()
    val recentSearches: Flow<List<SearchHistoryEntity>> = searchHistoryDao.getRecentSearches()
    val syncState: StateFlow<SyncState> = syncManager.syncState

    fun getListingsByCategory(category: String): Flow<List<ListingEntity>> {
        return listingDao.getListingsByCategory(category)
    }

    fun getListingById(id: String): Flow<ListingEntity?> {
        return listingDao.getListingById(id)
    }

    suspend fun toggleBookmark(id: String, currentSaved: Boolean, userId: String = "") = withContext(Dispatchers.IO) {
        val newSavedState = !currentSaved
        listingDao.updateSavedStatus(id, newSavedState)

        // Sync with Cloud Firestore
        val listing = listingDao.getListingDirect(id)
        if (listing != null) {
            syncManager.syncSingleItem(
                userId = userId,
                listing = listing.copy(isSaved = newSavedState),
                isSaved = newSavedState
            )
        }
    }

    suspend fun syncAllSavedWithCloud(userId: String): SyncState = withContext(Dispatchers.IO) {
        syncManager.performFullSync(userId)
    }

    suspend fun saveUserProfile(profile: UserProfileEntity) = withContext(Dispatchers.IO) {
        userProfileDao.saveProfile(profile)
    }

    suspend fun saveNotificationPrefs(prefs: NotificationPrefEntity) = withContext(Dispatchers.IO) {
        notificationPrefDao.savePrefs(prefs)
    }

    suspend fun markNotificationAsRead(id: Long) = withContext(Dispatchers.IO) {
        appNotificationDao.markAsRead(id)
    }

    suspend fun addNotification(notification: AppNotificationEntity) = withContext(Dispatchers.IO) {
        appNotificationDao.insert(notification)
    }

    suspend fun saveSearchQuery(query: String, category: String = "ALL", resultCount: Int = 0) = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            searchHistoryDao.deleteByQuery(trimmed)
            searchHistoryDao.insert(
                SearchHistoryEntity(
                    query = trimmed,
                    category = category,
                    resultCount = resultCount,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun addSearchQuery(query: String) = saveSearchQuery(query)

    suspend fun deleteSearchQuery(query: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.deleteByQuery(query.trim())
    }

    suspend fun deleteSearchById(id: Long) = withContext(Dispatchers.IO) {
        searchHistoryDao.deleteById(id)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAll()
    }

    // Admin CMS features: Updates both local Room DB and Cloud Firestore online collection
    suspend fun createOrUpdateListing(listing: ListingEntity): CloudWriteResult = withContext(Dispatchers.IO) {
        syncManager.unmarkListingDeleted(listing.id)
        NotificationEligibilityFilter.markListingNotified(context, listing.id)
        listingDao.insert(listing)
        syncManager.publishListingToCloud(listing)
    }

    suspend fun deleteListing(id: String): CloudWriteResult = withContext(Dispatchers.IO) {
        syncManager.markListingDeleted(id)
        listingDao.deleteById(id)
        appNotificationDao.deleteByTargetListingId(id)
        syncManager.deleteListingFromCloud(id)
    }

    suspend fun syncAdminCloudPending() = withContext(Dispatchers.IO) {
        syncManager.flushPendingCloudDeletes()
        syncManager.seedInitialListingsIfEmpty(InitialData.getInitialListings())
    }

    suspend fun broadcastNotification(
        title: String,
        message: String,
        category: String = "ALERT",
        targetListingId: String? = null
    ): CloudWriteResult = withContext(Dispatchers.IO) {
        // Record in local database
        addNotification(
            AppNotificationEntity(
                title = title,
                message = message,
                category = category,
                targetListingId = targetListingId
            )
        )
        // Publish to Cloud Firestore for all connected devices
        syncManager.publishBroadcastAlertToCloud(title, message, category, targetListingId)
    }

    suspend fun getListingDirect(id: String): ListingEntity? = withContext(Dispatchers.IO) {
        listingDao.getListingDirect(id)
    }

    suspend fun broadcastDeadlineAlert(listing: ListingEntity): CloudWriteResult = withContext(Dispatchers.IO) {
        val title = "⏰ अंतिम तिथि अनुस्मारक: ${listing.titleHi.ifBlank { listing.title }}"
        val message = "आवेदन की अंतिम तिथि ${listing.deadlineDate} है (${listing.daysRemaining} दिन शेष)। अभी विवरण देखें और समय पर आवेदन करें।"
        addNotification(
            AppNotificationEntity(
                title = title,
                message = message,
                category = "DEADLINE",
                targetListingId = listing.id,
                timestamp = System.currentTimeMillis()
            )
        )
        syncManager.publishDeadlineAlertToCloud(listing)
    }

    /**
     * Permanently deletes the signed-in user's Cloud Firestore data and clears all local user records
     * (bookmarks, search history, alert inbox, profile preferences, and notification preferences).
     */
    suspend fun deleteAllUserData(): Result<Unit> = withContext(Dispatchers.IO) {
        val cloudResult = syncManager.deleteUserCloudData()
        listingDao.clearAllSavedBookmarks()
        searchHistoryDao.clearAll()
        appNotificationDao.clearAll()
        userProfileDao.saveProfile(UserProfileEntity())
        notificationPrefDao.savePrefs(NotificationPrefEntity())
        cloudResult
    }
}
