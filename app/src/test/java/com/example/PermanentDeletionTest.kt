package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.InitialData
import com.example.data.repository.LabhXRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermanentDeletionTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: LabhXRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("yuvapanel_deleted_listings_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("yuvapanel_seed_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()

        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LabhXRepository(context, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun deletedListingIsPermanentlyRemovedAndNeverReseededOnRestart() = runBlocking {
        repository.initializeIfNeeded()

        val initialListings = repository.allListings.first()
        assertTrue("Initial seed should populate listings", initialListings.isNotEmpty())

        val targetId = "EXM_UPSC_001"
        assertTrue(initialListings.any { it.id == targetId })

        // Delete target listing from admin repository
        repository.deleteListing(targetId)

        // Verify removed from Room and linked notifications cleared
        assertNull(repository.getListingDirect(targetId))
        assertTrue(repository.syncManager.getDeletedListingIds().contains(targetId))
        val notificationsAfterDelete = repository.notifications.first()
        assertFalse(notificationsAfterDelete.any { it.targetListingId == targetId })

        // Simulate app restart / retryNetworkConnection calling initializeIfNeeded()
        repository.initializeIfNeeded()
        assertNull("Deleted listing must NOT reappear after re-initialization", repository.getListingDirect(targetId))
    }

    @Test
    fun deletingAllListingsNeverTriggersReseedOnRestart() = runBlocking {
        repository.initializeIfNeeded()

        val allIds = InitialData.getInitialListings().map { it.id }
        for (id in allIds) {
            repository.deleteListing(id)
        }

        assertEquals(0, database.listingDao().getCount())

        // Simulate app restart when local DB count == 0
        repository.initializeIfNeeded()
        assertEquals(
            "Empty listing table after admin deletion must stay empty and never re-seed InitialData",
            0,
            database.listingDao().getCount()
        )
    }

    @Test
    fun recreatingDeletedListingClearsDeletedTombstone() = runBlocking {
        repository.initializeIfNeeded()
        val sample = InitialData.getInitialListings().first()

        repository.deleteListing(sample.id)
        assertNull(repository.getListingDirect(sample.id))
        assertTrue(repository.syncManager.getDeletedListingIds().contains(sample.id))

        // Admin explicitly creates/re-publishes listing with same ID
        repository.createOrUpdateListing(sample)
        assertFalse(repository.syncManager.getDeletedListingIds().contains(sample.id))
        assertEquals(sample.title, repository.getListingDirect(sample.id)?.title)
    }

    @Test
    fun remoteDeletionTombstoneDoesNotQueueAdminCloudDeleteAndClearsDedup() = runBlocking {
        repository.initializeIfNeeded()
        val targetId = "EXM_UPSC_001"
        com.example.util.NotificationEligibilityFilter.markListingNotified(context, targetId)
        assertTrue(com.example.util.NotificationEligibilityFilter.hasAlreadyNotified(context, targetId))

        com.example.data.sync.FirestoreSyncManager.markRemoteDeletedInPrefs(context, targetId)
        database.listingDao().deleteById(targetId)
        database.appNotificationDao().deleteByTargetListingId(targetId)
        com.example.util.NotificationEligibilityFilter.clearListingNotified(context, targetId)

        assertTrue(repository.syncManager.getDeletedListingIds().contains(targetId))
        assertFalse(repository.syncManager.getPendingCloudDeleteIds().contains(targetId))
        assertFalse(com.example.util.NotificationEligibilityFilter.hasAlreadyNotified(context, targetId))
        assertNull(repository.getListingDirect(targetId))
    }
}

