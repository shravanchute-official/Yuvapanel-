package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.sync.RealtimeDatabaseSyncManager
import com.example.util.NotificationEligibilityFilter
import com.example.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker (every 15 minutes when connected) that synchronizes
 * `/listings` and `/deleted_listings` from Cloud Firestore while the app is backgrounded or closed,
 * purges deleted listings/notifications, and dispatches filtered notifications for eligible new listings.
 */
class BackgroundListingsSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val db = AppDatabase.getInstance(applicationContext)
            val syncManager = RealtimeDatabaseSyncManager(applicationContext, db.listingDao())
            val newlyDetected = syncManager.syncOneShotFromCloud(db.appNotificationDao())

            if (newlyDetected.isEmpty()) {
                return@withContext Result.success()
            }

            val prefsEntity = db.notificationPrefDao().getPrefsDirect()
            val profileEntity = db.userProfileDao().getProfileDirect()
            val prefsSnapshot = if (prefsEntity != null || profileEntity != null) {
                NotificationEligibilityFilter.fromEntities(prefsEntity, profileEntity)
            } else {
                NotificationEligibilityFilter.fromFcmSharedPrefs(applicationContext)
            }

            val isHindi = (profileEntity?.preferredLanguage ?: "HI") == "HI"

            for (listing in newlyDetected) {
                if (NotificationEligibilityFilter.hasAlreadyNotified(applicationContext, listing.id)) {
                    continue
                }
                if (!NotificationEligibilityFilter.shouldNotifyForListing(listing, prefsSnapshot)) {
                    continue
                }

                NotificationEligibilityFilter.markListingNotified(applicationContext, listing.id)

                val title = if (isHindi) {
                    "📢 नई लिस्टिंग: ${listing.titleHi.ifBlank { listing.title }}"
                } else {
                    "📢 New Listing: ${listing.title}"
                }
                val message = if (isHindi) {
                    "${listing.sourceName} द्वारा नई लिस्टिंग जोड़ी गई। अंतिम तिथि: ${listing.deadlineDate}"
                } else {
                    "Added by ${listing.sourceName}. Last date: ${listing.deadlineDate}"
                }

                db.appNotificationDao().insert(
                    AppNotificationEntity(
                        title = title,
                        message = message,
                        category = listing.category,
                        targetListingId = listing.id,
                        timestamp = System.currentTimeMillis(),
                        isRead = false
                    )
                )

                NotificationHelper.sendNotification(
                    context = applicationContext,
                    title = title,
                    message = message,
                    notificationId = (listing.id.hashCode() and 0x7FFFFFFF),
                    targetListingId = listing.id,
                    category = listing.category
                )
            }

            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Background sync notice: ${e.message}")
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "BgListingsSyncWorker"
        private const val UNIQUE_WORK_NAME = "yuvapanel_periodic_cloud_listings_sync"

        fun schedulePeriodicSync(context: Context) {
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = PeriodicWorkRequestBuilder<BackgroundListingsSyncWorker>(
                    15, TimeUnit.MINUTES
                )
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed scheduling periodic sync worker: ${e.message}")
            }
        }
    }
}
