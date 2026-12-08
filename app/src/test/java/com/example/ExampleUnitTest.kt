package com.example

import com.example.data.local.ListingEntity
import com.example.data.sync.SavedListingFirestoreDto
import com.example.data.sync.SyncState
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testSavedListingFirestoreDtoMapping() {
    val listing = ListingEntity(
      id = "scheme_pmkv4",
      title = "Pradhan Mantri Kaushal Vikas Yojana 4.0",
      titleHi = "प्रधानमंत्री कौशल विकास योजना 4.0",
      description = "Free skill training program",
      descriptionHi = "मुफ्त कौशल प्रशिक्षण कार्यक्रम",
      category = "SCHEME",
      state = "All India",
      educationLevel = "Class 8-10",
      reservationCategory = "All",
      gender = "All",
      eligibilityCriteria = "Age 15-45 years",
      eligibilityCriteriaHi = "आयु 15-45 वर्ष",
      requiredDocuments = "Aadhaar Card",
      requiredDocumentsHi = "आधार कार्ड",
      applicationProcess = "Online on skillindia.gov.in",
      applicationProcessHi = "skillindia.gov.in पर ऑनलाइन",
      officialLink = "https://www.skillindia.gov.in",
      sourceName = "Ministry of Skill Development",
      announcementDate = "01-09-2025",
      deadlineDate = "31-03-2026",
      daysRemaining = 191,
      isSaved = true
    )

    val dto = SavedListingFirestoreDto(
      listingId = listing.id,
      userId = "test_user_123",
      title = listing.title,
      titleHi = listing.titleHi,
      category = listing.category,
      state = listing.state,
      educationLevel = listing.educationLevel,
      deadlineDate = listing.deadlineDate,
      officialLink = listing.officialLink,
      sourceName = listing.sourceName,
      isSaved = listing.isSaved
    )

    assertEquals("scheme_pmkv4", dto.listingId)
    assertEquals("test_user_123", dto.userId)
    assertEquals("SCHEME", dto.category)
    assertTrue(dto.isSaved)
  }

  @Test
  fun testSyncStateTransitions() {
    val idle = SyncState.Idle
    val syncing = SyncState.Syncing
    val success = SyncState.Success(syncedCount = 5, lastSyncedAt = 1000L)
    val error = SyncState.Error("Network failure", isConfigMissing = false)

    assertEquals(SyncState.Idle, idle)
    assertEquals(SyncState.Syncing, syncing)
    assertEquals(5, success.syncedCount)
    assertEquals(1000L, success.lastSyncedAt)
    assertEquals("Network failure", error.message)
    assertFalse(error.isConfigMissing)
  }

  @Test
  fun testAdminGoogleIdTokenSignInRejectsBlankTokenAndUninitializedFirebase() = kotlinx.coroutines.runBlocking {
    val authManager = com.example.data.auth.FirebaseAuthManager()

    val blankAdminToken = authManager.signInAdminWithGoogleIdToken("   ")
    assertTrue("Blank Admin Google ID token must fail", blankAdminToken.isFailure)

    val uninitAdminSignIn = authManager.signInAdminWithGoogleIdToken("sample_token")
    assertTrue("Uninitialized FirebaseAuth on JVM must fail gracefully", uninitAdminSignIn.isFailure)
  }

  @Test
  fun testAdMobIsEmulatorFalseOnJvm() {
    // Verify null-safe Build field handling on JVM
    assertFalse(com.example.ui.components.AdMobManager.isEmulator())
  }

  @Test
  fun testInterstitialFrequencyCapSkipsFirstExitAndRespectsCooldown() {
    val t0 = 1_000_000L
    // First exit in session must never show an ad
    assertFalse(
      com.example.ui.components.AdMobManager.shouldShowInterstitialOnExit(
        detailExitCount = 1,
        lastShownAtMillis = 0L,
        nowMillis = t0
      )
    )
    // Second exit with no prior impression is eligible
    assertTrue(
      com.example.ui.components.AdMobManager.shouldShowInterstitialOnExit(
        detailExitCount = 2,
        lastShownAtMillis = 0L,
        nowMillis = t0
      )
    )
    // Repeated rapid back-press exits within 1 minute must all be blocked
    for (offsetSeconds in listOf(10L, 30L, 59L)) {
      assertFalse(
        "Repeated back press at +${offsetSeconds}s must be blocked by cooldown",
        com.example.ui.components.AdMobManager.shouldShowInterstitialOnExit(
          detailExitCount = 3 + offsetSeconds.toInt(),
          lastShownAtMillis = t0,
          nowMillis = t0 + offsetSeconds * 1000L
        )
      )
    }
    // Exit after cooldown expires is eligible again
    assertTrue(
      com.example.ui.components.AdMobManager.shouldShowInterstitialOnExit(
        detailExitCount = 6,
        lastShownAtMillis = t0,
        nowMillis = t0 + com.example.ui.components.AdMobManager.INTERSTITIAL_COOLDOWN_MS
      )
    )
  }

  @Test
  fun testAdminCloudAuthEvaluationMatchesAuthorizedEmailOnly() {
    val authManager = com.example.data.auth.FirebaseAuthManager()

    // Unverified / null inputs
    assertTrue(
      authManager.evaluateAdminAuthState(null, false, null)
        is com.example.data.auth.AdminCloudAuthState.Unverified
    )
    assertTrue(
      authManager.evaluateAdminAuthState("shravanchute68@gmail.com", true, "")
        is com.example.data.auth.AdminCloudAuthState.Unverified
    )

    // Authorized email (case/whitespace normalized) + verified email -> VerifiedAdmin
    val verified = authManager.evaluateAdminAuthState(" ShravanChute68@gmail.com ", true, "admin_uid_1")
    assertTrue(verified is com.example.data.auth.AdminCloudAuthState.VerifiedAdmin)
    assertEquals("shravanchute68@gmail.com", (verified as com.example.data.auth.AdminCloudAuthState.VerifiedAdmin).email)

    // Same email without email verification -> UnauthorizedAccount
    val unverifiedEmail = authManager.evaluateAdminAuthState("shravanchute68@gmail.com", false, "admin_uid_1")
    assertTrue(unverifiedEmail is com.example.data.auth.AdminCloudAuthState.UnauthorizedAccount)

    // Any other Google email -> UnauthorizedAccount
    val otherUser = authManager.evaluateAdminAuthState("student@gmail.com", true, "student_uid_2")
    assertTrue(otherUser is com.example.data.auth.AdminCloudAuthState.UnauthorizedAccount)
    assertEquals("student@gmail.com", (otherUser as com.example.data.auth.AdminCloudAuthState.UnauthorizedAccount).email)
  }

  @Test
  fun testNotificationEligibilityFilterRespectsUserPreferences() {
    val studentPrefs = com.example.util.NotificationPrefsSnapshot(
      masterEnabled = true,
      schemesEnabled = true,
      examsEnabled = false,
      scholarshipsEnabled = true,
      selectedState = "Madhya Pradesh",
      selectedEducationLevel = "Class 11-12"
    )

    // Master switch disabled blocks everything
    assertFalse(
      com.example.util.NotificationEligibilityFilter.shouldNotifyForListing(
        listingCategory = "SCHEME",
        listingState = "All India",
        listingEducation = "All",
        prefs = studentPrefs.copy(masterEnabled = false)
      )
    )

    // Unsubscribed category (EXAM disabled) is filtered out
    assertFalse(
      com.example.util.NotificationEligibilityFilter.shouldNotifyForListing(
        listingCategory = "EXAM",
        listingState = "All India",
        listingEducation = "All",
        prefs = studentPrefs
      )
    )

    // State mismatch ("Uttar Pradesh" != "Madhya Pradesh") is filtered out
    assertFalse(
      com.example.util.NotificationEligibilityFilter.shouldNotifyForListing(
        listingCategory = "SCHEME",
        listingState = "Uttar Pradesh",
        listingEducation = "All",
        prefs = studentPrefs
      )
    )

    // National ("All India") matches state-specific user
    assertTrue(
      com.example.util.NotificationEligibilityFilter.shouldNotifyForListing(
        listingCategory = "SCHEME",
        listingState = "All India",
        listingEducation = "All",
        prefs = studentPrefs
      )
    )

    // Higher education requirement (Undergraduate > Class 11-12) is filtered out
    assertFalse(
      com.example.util.NotificationEligibilityFilter.shouldNotifyForListing(
        listingCategory = "SCHOLARSHIP",
        listingState = "Madhya Pradesh",
        listingEducation = "Undergraduate",
        prefs = studentPrefs
      )
    )

    // Lower or equal education requirement (Class 8-10 <= Class 11-12) is eligible
    assertTrue(
      com.example.util.NotificationEligibilityFilter.shouldNotifyForListing(
        listingCategory = "SCHOLARSHIP",
        listingState = "Madhya Pradesh",
        listingEducation = "Class 8-10",
        prefs = studentPrefs
      )
    )
  }

  @Test
  fun testFcmPayloadResolutionSupportsBilingualCopyAndDefaults() {
    val payload = mapOf(
      "title" to "📢 नई लिस्टिंग: छात्रवृत्ति योजना",
      "message" to "आधिकारिक पोर्टल द्वारा नई लिस्टिंग जोड़ी गई।",
      "title_hi" to "📢 नई लिस्टिंग: छात्रवृत्ति योजना",
      "message_hi" to "आधिकारिक पोर्टल द्वारा नई लिस्टिंग जोड़ी गई।",
      "title_en" to "📢 New Listing: Scholarship Scheme",
      "message_en" to "Added by Official Portal."
    )

    val (hiTitle, hiBody) = com.example.util.YuvapanelFirebaseMessagingService.resolvePushPayloadCopy(
      data = payload,
      notificationTitle = null,
      notificationBody = null,
      category = "SCHOLARSHIP",
      isHindi = true
    )
    assertEquals("📢 नई लिस्टिंग: छात्रवृत्ति योजना", hiTitle)
    assertEquals("आधिकारिक पोर्टल द्वारा नई लिस्टिंग जोड़ी गई।", hiBody)

    val (enTitle, enBody) = com.example.util.YuvapanelFirebaseMessagingService.resolvePushPayloadCopy(
      data = payload,
      notificationTitle = null,
      notificationBody = null,
      category = "SCHOLARSHIP",
      isHindi = false
    )
    assertEquals("📢 New Listing: Scholarship Scheme", enTitle)
    assertEquals("Added by Official Portal.", enBody)

    // Normalize all-caps brand if present in incoming alert
    val (normTitle, _) = com.example.util.YuvapanelFirebaseMessagingService.resolvePushPayloadCopy(
      data = mapOf("title" to "📢 YUVAPANEL Alert", "message" to "Check update"),
      notificationTitle = null,
      notificationBody = null,
      category = "GENERAL",
      isHindi = false
    )
    assertEquals("📢 Yuvapanel Alert", normTitle)
  }

  @Test
  fun testFcmTokenMaskingAndTopicCountDiagnostics() {
    assertEquals("", com.example.util.YuvapanelFirebaseMessagingService.maskToken(null))
    assertEquals("", com.example.util.YuvapanelFirebaseMessagingService.maskToken("   "))
    assertEquals("abcd••••wxyz", com.example.util.YuvapanelFirebaseMessagingService.maskToken("abcdef1234wxyz"))
    assertEquals(
      "fcm_token_••••••12345678",
      com.example.util.YuvapanelFirebaseMessagingService.maskToken("fcm_token_abcdef_middle_part_12345678")
    )

    val disabledStatus = com.example.util.FcmInterestTopicStatus(
      masterEnabled = false,
      schemesEnabled = true,
      examsEnabled = true,
      scholarshipsEnabled = true,
      stateTopic = "state_all_india",
      educationTopic = "edu_all",
      onlySavedReminders = false
    )
    assertEquals(0, com.example.util.YuvapanelFirebaseMessagingService.countActiveTopics(disabledStatus))

    val activeStatus = com.example.util.FcmInterestTopicStatus(
      masterEnabled = true,
      schemesEnabled = true,
      examsEnabled = false,
      scholarshipsEnabled = true,
      stateTopic = "state_madhya_pradesh",
      educationTopic = "edu_all,edu_class_8_10,edu_class_11_12",
      onlySavedReminders = false
    )
    // 3 base (all_students + deadline + state) + 2 categories (schemes + scholarships) + 3 edu topics = 8
    assertEquals(8, com.example.util.YuvapanelFirebaseMessagingService.countActiveTopics(activeStatus))
  }
}


