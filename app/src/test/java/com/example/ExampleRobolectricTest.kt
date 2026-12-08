package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ListingEntity
import com.example.data.local.UserProfileEntity
import com.example.data.repository.LabhXRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Yuvapanel", appName)
  }

  @Test
  fun `deleteAllUserData clears bookmarks searches notifications and profile`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.getInstance(context)
    val repository = LabhXRepository(context, db)

    repository.saveUserProfile(
      UserProfileEntity(
        isOnboarded = true,
        selectedState = "Maharashtra",
        userName = "Test Student",
        phoneNumber = "9999999999",
        isAuthenticated = true
      )
    )
    repository.saveSearchQuery("scholarship", "SCHOLARSHIP", 2)
    repository.addNotification(
      AppNotificationEntity(title = "Alert", message = "Test alert", category = "ALERT")
    )
    db.listingDao().insert(
      ListingEntity(
        id = "test_delete_item",
        title = "Test Scheme",
        titleHi = "टेस्ट योजना",
        description = "Description",
        descriptionHi = "विवरण",
        category = "SCHEME",
        state = "All India",
        educationLevel = "All",
        reservationCategory = "All",
        gender = "All",
        eligibilityCriteria = "All",
        eligibilityCriteriaHi = "सभी",
        requiredDocuments = "Aadhaar",
        requiredDocumentsHi = "आधार",
        applicationProcess = "Online",
        applicationProcessHi = "ऑनलाइन",
        officialLink = "https://india.gov.in",
        sourceName = "India Portal",
        announcementDate = "01-01-2026",
        deadlineDate = "31-12-2026",
        daysRemaining = 30,
        isSaved = true
      )
    )

    repository.deleteAllUserData()

    val saved = db.listingDao().getSavedListingsDirect()
    val profile = db.userProfileDao().getProfileDirect()
    val searches = db.searchHistoryDao().getCount()
    val notifications = db.appNotificationDao().getAllNotifications().first()

    assertEquals(0, saved.size)
    assertEquals(0, searches)
    assertEquals(0, notifications.size)
    assertEquals(false, profile?.isAuthenticated)
    assertEquals(false, profile?.isOnboarded)
    assertEquals("", profile?.phoneNumber)
  }
}
