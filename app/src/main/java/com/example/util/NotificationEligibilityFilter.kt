package com.example.util

import android.content.Context
import androidx.core.content.edit
import com.example.data.local.ListingEntity
import com.example.data.local.NotificationPrefEntity
import com.example.data.local.UserProfileEntity

data class NotificationPrefsSnapshot(
    val masterEnabled: Boolean = true,
    val schemesEnabled: Boolean = true,
    val examsEnabled: Boolean = true,
    val scholarshipsEnabled: Boolean = true,
    val selectedState: String = "All India",
    val selectedEducationLevel: String = "All"
)

/**
 * Shared preference-based notification filter and persistent deduplication registry
 * used by real-time Firestore listeners, WorkManager background sync, and FCM push handling.
 */
object NotificationEligibilityFilter {

    private const val PREFS_NAME = "yuvapanel_notified_listings_prefs"
    private const val KEY_NOTIFIED_IDS = "notified_listing_ids"
    private const val KEY_FIRST_SEEN_AT = "app_first_seen_at_millis"

    fun fromEntities(
        prefs: NotificationPrefEntity?,
        profile: UserProfileEntity?
    ): NotificationPrefsSnapshot {
        val safePrefs = prefs ?: NotificationPrefEntity()
        val safeProfile = profile ?: UserProfileEntity()
        return NotificationPrefsSnapshot(
            masterEnabled = safePrefs.masterEnabled,
            schemesEnabled = safePrefs.schemesEnabled,
            examsEnabled = safePrefs.examsEnabled,
            scholarshipsEnabled = safePrefs.scholarshipsEnabled,
            selectedState = safeProfile.selectedState,
            selectedEducationLevel = safeProfile.selectedEducationLevel
        )
    }

    fun fromFcmSharedPrefs(context: Context): NotificationPrefsSnapshot {
        val sp = context.getSharedPreferences(
            YuvapanelFirebaseMessagingService.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return NotificationPrefsSnapshot(
            masterEnabled = sp.getBoolean(YuvapanelFirebaseMessagingService.KEY_MASTER_ENABLED, true),
            schemesEnabled = sp.getBoolean(YuvapanelFirebaseMessagingService.KEY_SUBSCRIBED_SCHEMES, true),
            examsEnabled = sp.getBoolean(YuvapanelFirebaseMessagingService.KEY_SUBSCRIBED_EXAMS, true),
            scholarshipsEnabled = sp.getBoolean(YuvapanelFirebaseMessagingService.KEY_SUBSCRIBED_SCHOLARSHIPS, true),
            selectedState = sp.getString(YuvapanelFirebaseMessagingService.KEY_CURRENT_STATE, "All India") ?: "All India",
            selectedEducationLevel = sp.getString(YuvapanelFirebaseMessagingService.KEY_CURRENT_EDU, "All") ?: "All"
        )
    }

    fun shouldNotifyForListing(
        listingCategory: String,
        listingState: String?,
        listingEducation: String?,
        prefs: NotificationPrefsSnapshot
    ): Boolean {
        if (!prefs.masterEnabled) return false

        when (listingCategory.trim().uppercase()) {
            "SCHEME" -> if (!prefs.schemesEnabled) return false
            "EXAM" -> if (!prefs.examsEnabled) return false
            "SCHOLARSHIP" -> if (!prefs.scholarshipsEnabled) return false
        }

        val targetState = listingState?.trim().orEmpty()
        if (targetState.isNotEmpty() &&
            !targetState.equals("All India", ignoreCase = true) &&
            !prefs.selectedState.equals("All India", ignoreCase = true) &&
            !targetState.equals(prefs.selectedState, ignoreCase = true)
        ) {
            return false
        }

        val targetEdu = listingEducation?.trim().orEmpty()
        if (targetEdu.isNotEmpty() &&
            !targetEdu.equals("All", ignoreCase = true) &&
            !targetEdu.equals("All Levels", ignoreCase = true) &&
            !prefs.selectedEducationLevel.equals("All", ignoreCase = true) &&
            !EducationEligibilityHelper.isEducationEligible(prefs.selectedEducationLevel, targetEdu)
        ) {
            return false
        }

        return true
    }

    fun shouldNotifyForListing(
        listing: ListingEntity,
        prefs: NotificationPrefsSnapshot
    ): Boolean = shouldNotifyForListing(
        listingCategory = listing.category,
        listingState = listing.state,
        listingEducation = listing.educationLevel,
        prefs = prefs
    )

    fun getOrInitFirstSeenAt(context: Context): Long {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(sp) {
            val existing = sp.getLong(KEY_FIRST_SEEN_AT, 0L)
            if (existing > 0L) return existing
            val now = System.currentTimeMillis()
            sp.edit { putLong(KEY_FIRST_SEEN_AT, now) }
            return now
        }
    }

    fun hasAlreadyNotified(context: Context, listingId: String): Boolean {
        if (listingId.isBlank()) return false
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(sp) {
            val set = sp.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet()
            return set.contains(listingId)
        }
    }

    fun markListingNotified(context: Context, listingId: String) {
        if (listingId.isBlank()) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(sp) {
            val updated = (sp.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet()).toMutableSet()
            updated.add(listingId)
            sp.edit { putStringSet(KEY_NOTIFIED_IDS, updated) }
        }
    }

    fun clearListingNotified(context: Context, listingId: String) {
        if (listingId.isBlank()) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(sp) {
            val updated = (sp.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet()).toMutableSet()
            if (updated.remove(listingId)) {
                sp.edit { putStringSet(KEY_NOTIFIED_IDS, updated) }
            }
        }
    }
}
