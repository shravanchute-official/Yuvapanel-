package com.example.util

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.local.NotificationPrefEntity
import com.example.data.local.UserProfileEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class YuvapanelFirebaseMessagingService : FirebaseMessagingService() {

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM Registration Token received (length=${token.length})")

        // 1. Save token locally in SharedPreferences & reset cloud sync state
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_FCM_TOKEN, token)
            putBoolean(KEY_TOKEN_SYNCED_TO_CLOUD, false)
            remove(KEY_LAST_PUSH_ERROR)
        }

        // 2. Automatically subscribe device to default broadcast topic
        subscribeTopic(TOPIC_ALL_STUDENTS)

        // 3. Register token with Cloud Firestore if available
        uploadTokenToFirestore(applicationContext, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM Message received from: ${remoteMessage.from}, data: ${remoteMessage.data}")

        val data = remoteMessage.data
        val type = data["type"] ?: "GENERAL"
        val listingId = data["target_listing_id"] ?: data["listing_id"]

        // Silent cross-device listing deletion handling (even when app is killed)
        if (type.equals("LISTING_DELETED", ignoreCase = true) && !listingId.isNullOrBlank()) {
            com.example.data.sync.FirestoreSyncManager.markRemoteDeletedInPrefs(applicationContext, listingId)
            NotificationEligibilityFilter.clearListingNotified(applicationContext, listingId)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getInstance(applicationContext)
                    db.listingDao().deleteById(listingId)
                    db.appNotificationDao().deleteByTargetListingId(listingId)
                } catch (e: Exception) {
                    Log.w(TAG, "Notice deleting listing $listingId from Room via FCM: ${e.message}")
                }
            }
            return
        }

        val category = (data["category"] ?: when (type) {
            "NEW_SCHEME", "SCHEME_UPDATE" -> "SCHEME"
            "EXAM_ALERT", "ADMIT_CARD" -> "EXAM"
            "SCHOLARSHIP_ALERT" -> "SCHOLARSHIP"
            "DEADLINE_REMINDER" -> "DEADLINE"
            else -> "GENERAL"
        }).uppercase()

        val targetState = data["target_state"] ?: data["state"]
        val targetEducation = data["target_education"] ?: data["education_level"]

        // Read user's local notification interest preferences & check shared eligibility filter
        val sharedPrefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val onlySavedReminders = sharedPrefs.getBoolean(KEY_ONLY_SAVED, false)
        val prefsSnapshot = NotificationEligibilityFilter.fromFcmSharedPrefs(applicationContext)

        if (!NotificationEligibilityFilter.shouldNotifyForListing(category, targetState, targetEducation, prefsSnapshot)) {
            Log.d(TAG, "FCM Push ignored by user preference filter (cat=$category, state=$targetState, edu=$targetEducation)")
            return
        }

        // Interest Filter 5: Only Saved Reminders Filter (applies to deadline alerts)
        if (onlySavedReminders && !listingId.isNullOrBlank() && (category == "DEADLINE" || type == "DEADLINE_REMINDER")) {
            try {
                val db = AppDatabase.getInstance(applicationContext)
                val listing = db.listingDao().getListingByIdDirect(listingId)
                if (listing == null || !listing.isSaved) {
                    Log.d(TAG, "FCM Push ignored: User only wants reminders for saved/bookmarked items.")
                    return
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error checking saved status for listing $listingId: ${e.message}")
            }
        }

        // Deduplicate new-listing pushes against WorkManager/Firestore real-time listener alerts
        val isListingAlert = !listingId.isNullOrBlank() &&
            type != "DEADLINE_REMINDER" &&
            category != "DEADLINE"
        if (isListingAlert) {
            if (NotificationEligibilityFilter.hasAlreadyNotified(applicationContext, listingId!!)) {
                Log.d(TAG, "FCM Push ignored: Listing $listingId already notified on this device.")
                return
            }
            NotificationEligibilityFilter.markListingNotified(applicationContext, listingId)
        }

        // Resolve bilingual title and message based on user's saved language preference
        val preferredLang = sharedPrefs.getString(KEY_PREFERRED_LANGUAGE, null)
            ?: try {
                kotlinx.coroutines.runBlocking {
                    AppDatabase.getInstance(applicationContext).userProfileDao().getProfileDirect()?.preferredLanguage
                }
            } catch (_: Exception) {
                null
            }
            ?: "EN"
        val isHindi = preferredLang.equals("HI", ignoreCase = true)

        val (title, body) = resolvePushPayloadCopy(
            data = data,
            notificationTitle = remoteMessage.notification?.title,
            notificationBody = remoteMessage.notification?.body,
            category = category,
            isHindi = isHindi
        )

        val notificationId = (listingId?.hashCode() ?: System.currentTimeMillis().toInt()) and 0x7FFFFFFF
        val isDeadlineUrgent = category == "DEADLINE" || type == "DEADLINE_REMINDER"

        // 1. Dispatch system status bar notification with direct deep link target
        NotificationHelper.sendNotification(
            context = applicationContext,
            title = title,
            message = body,
            notificationId = notificationId,
            targetListingId = listingId,
            category = category,
            isDeadlineUrgent = isDeadlineUrgent
        )

        // 2. Persist notification in local Room database so student can review it in Notifications tab
        try {
            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getInstance(applicationContext)
                db.appNotificationDao().insert(
                    AppNotificationEntity(
                        title = title,
                        message = body,
                        category = category,
                        targetListingId = listingId,
                        timestamp = System.currentTimeMillis(),
                        isRead = false
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Notice recording incoming FCM message to Room DB: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "YuvapanelFCM"
        const val PREFS_NAME = "yuvapanel_fcm_prefs"
        const val KEY_FCM_TOKEN = "cached_fcm_token"
        const val KEY_TOKEN_SYNCED_TO_CLOUD = "fcm_token_synced_to_cloud"
        const val KEY_TOKEN_SYNC_TIME = "fcm_token_sync_time"
        const val KEY_LAST_PUSH_ERROR = "fcm_last_push_error"
        const val KEY_PREFERRED_LANGUAGE = "pref_preferred_language"

        const val KEY_MASTER_ENABLED = "pref_master_enabled"
        const val KEY_SUBSCRIBED_SCHEMES = "pref_sub_schemes"
        const val KEY_SUBSCRIBED_EXAMS = "pref_sub_exams"
        const val KEY_SUBSCRIBED_SCHOLARSHIPS = "pref_sub_scholarships"
        const val KEY_ONLY_SAVED = "pref_only_saved"
        const val KEY_CURRENT_STATE = "pref_current_state"
        const val KEY_CURRENT_STATE_TOPIC = "pref_current_state_topic"
        const val KEY_CURRENT_EDU = "pref_current_edu"
        const val KEY_CURRENT_EDU_TOPIC = "pref_current_edu_topic"

        // Primary Interest Topics
        const val TOPIC_ALL_STUDENTS = "all_students"
        const val TOPIC_INTEREST_SCHEMES = "interest_schemes"
        const val TOPIC_INTEREST_EXAMS = "interest_exams"
        const val TOPIC_INTEREST_SCHOLARSHIPS = "interest_scholarships"
        const val TOPIC_DEADLINE_ALERTS = "deadline_alerts"

        /**
         * Converts state name into valid FCM topic: [a-zA-Z0-9-_.~%]{1,900}
         */
        fun getStateTopic(state: String): String {
            val clean = state.trim().lowercase().replace(" ", "_").replace(Regex("[^a-z0-9_]"), "")
            return "state_${if (clean.isBlank()) "all_india" else clean}"
        }

        /**
         * Converts education level into valid FCM topic
         */
        fun getEducationTopic(edu: String): String {
            val clean = edu.trim().lowercase().replace(" ", "_").replace(Regex("[^a-z0-9_]"), "")
            return "edu_${if (clean.isBlank()) "all" else clean}"
        }

        /**
         * Sanitizes listing ID to comply with FCM topic naming rules: [a-zA-Z0-9-_.~%]{1,900}
         */
        fun getTopicForListing(listingId: String): String {
            val sanitized = listingId.replace(Regex("[^a-zA-Z0-9-_]"), "_")
            return "deadline_$sanitized"
        }

        fun subscribeTopic(topic: String) {
            if (topic.isBlank()) return
            try {
                FirebaseMessaging.getInstance().subscribeToTopic(topic)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Log.d(TAG, "Subscribed device to FCM topic: $topic")
                        } else {
                            Log.w(TAG, "Failed subscribing to topic $topic: ${task.exception?.message}")
                        }
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Error in subscribeTopic $topic: ${e.message}")
            }
        }

        fun unsubscribeTopic(topic: String) {
            if (topic.isBlank()) return
            try {
                FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Log.d(TAG, "Unsubscribed device from FCM topic: $topic")
                        } else {
                            Log.w(TAG, "Failed unsubscribing from topic $topic: ${task.exception?.message}")
                        }
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Error in unsubscribeTopic $topic: ${e.message}")
            }
        }

        /**
         * Synchronizes all FCM interest-based topic subscriptions whenever user modifies
         * notification preferences or profile interests (state, education).
         */
        fun syncUserInterestTopics(context: Context, prefs: NotificationPrefEntity, profile: UserProfileEntity) {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = sp.edit()

            editor.putBoolean(KEY_MASTER_ENABLED, prefs.masterEnabled)
            editor.putBoolean(KEY_SUBSCRIBED_SCHEMES, prefs.schemesEnabled)
            editor.putBoolean(KEY_SUBSCRIBED_EXAMS, prefs.examsEnabled)
            editor.putBoolean(KEY_SUBSCRIBED_SCHOLARSHIPS, prefs.scholarshipsEnabled)
            editor.putBoolean(KEY_ONLY_SAVED, prefs.onlySavedReminders)
            editor.putString(KEY_CURRENT_STATE, profile.selectedState)
            editor.putString(KEY_CURRENT_EDU, profile.selectedEducationLevel)
            editor.putString(KEY_PREFERRED_LANGUAGE, profile.preferredLanguage)

            if (!prefs.masterEnabled) {
                // Master notifications disabled -> unsubscribe from all category and interest topics
                unsubscribeTopic(TOPIC_INTEREST_SCHEMES)
                unsubscribeTopic(TOPIC_INTEREST_EXAMS)
                unsubscribeTopic(TOPIC_INTEREST_SCHOLARSHIPS)
                unsubscribeTopic(TOPIC_DEADLINE_ALERTS)

                sp.getString(KEY_CURRENT_STATE_TOPIC, null)?.let { unsubscribeTopic(it) }
                sp.getString(KEY_CURRENT_EDU_TOPIC, null)?.split(",")?.forEach { topic ->
                    if (topic.isNotBlank()) unsubscribeTopic(topic)
                }

                editor.remove(KEY_CURRENT_STATE_TOPIC)
                editor.remove(KEY_CURRENT_EDU_TOPIC)
                editor.apply()
                Log.d(TAG, "Master notifications disabled. All interest topics unsubscribed.")
                return
            }

            // Always subscribe to general student broadcast
            subscribeTopic(TOPIC_ALL_STUDENTS)

            // 1. Schemes Interest Topic
            if (prefs.schemesEnabled) {
                subscribeTopic(TOPIC_INTEREST_SCHEMES)
            } else {
                unsubscribeTopic(TOPIC_INTEREST_SCHEMES)
            }

            // 2. Competitive Exams Interest Topic
            if (prefs.examsEnabled) {
                subscribeTopic(TOPIC_INTEREST_EXAMS)
            } else {
                unsubscribeTopic(TOPIC_INTEREST_EXAMS)
            }

            // 3. Scholarships Interest Topic
            if (prefs.scholarshipsEnabled) {
                subscribeTopic(TOPIC_INTEREST_SCHOLARSHIPS)
            } else {
                unsubscribeTopic(TOPIC_INTEREST_SCHOLARSHIPS)
            }

            // 4. Deadline Alerts Topic
            subscribeTopic(TOPIC_DEADLINE_ALERTS)

            // 5. State-specific Interest Topic
            val newStateTopic = getStateTopic(profile.selectedState)
            val oldStateTopic = sp.getString(KEY_CURRENT_STATE_TOPIC, null)
            if (oldStateTopic != null && oldStateTopic != newStateTopic) {
                unsubscribeTopic(oldStateTopic)
            }
            subscribeTopic(newStateTopic)
            editor.putString(KEY_CURRENT_STATE_TOPIC, newStateTopic)

            // 6. Cumulative Hierarchical Education Topics (Tier >= Target Tier)
            val newEduTopics = EducationEligibilityHelper.getCumulativeEducationTopics(profile.selectedEducationLevel)
            val oldEduTopicsRaw = sp.getString(KEY_CURRENT_EDU_TOPIC, null)
            val oldEduTopics = oldEduTopicsRaw?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

            // Unsubscribe from obsolete topics
            for (oldTopic in oldEduTopics) {
                if (!newEduTopics.contains(oldTopic)) {
                    unsubscribeTopic(oldTopic)
                }
            }
            // Subscribe to all eligible cumulative tiers
            for (newTopic in newEduTopics) {
                subscribeTopic(newTopic)
            }
            editor.putString(KEY_CURRENT_EDU_TOPIC, newEduTopics.joinToString(","))

            editor.apply()
            Log.d(TAG, "FCM Interest topics synchronized: schemes=${prefs.schemesEnabled}, exams=${prefs.examsEnabled}, scholarships=${prefs.scholarshipsEnabled}, state=$newStateTopic, eduTopics=$newEduTopics")
        }

        /**
         * Subscribes the student's device to personalized deadline push notifications for a saved scheme/exam.
         */
        fun subscribeToSchemeDeadline(listingId: String) {
            if (listingId.isBlank()) return
            val topic = getTopicForListing(listingId)
            subscribeTopic(topic)
        }

        /**
         * Unsubscribes from deadline push notifications when the scheme/exam is removed from bookmarks.
         */
        fun unsubscribeFromSchemeDeadline(listingId: String) {
            if (listingId.isBlank()) return
            val topic = getTopicForListing(listingId)
            unsubscribeTopic(topic)
        }

        fun subscribeAllStudentsTopic() = subscribeTopic(TOPIC_ALL_STUDENTS)
        fun subscribeDeadlineAlertsTopic() = subscribeTopic(TOPIC_DEADLINE_ALERTS)

        /**
         * Ensures the current FCM token is fetched, cached, and uploaded to Firestore,
         * and default broadcast/deadline topics are subscribed on every app launch or manual refresh.
         */
        @Suppress("DEPRECATION")
        fun syncCurrentTokenAndTopics(context: Context, onComplete: (() -> Unit)? = null) {
            subscribeAllStudentsTopic()
            subscribeDeadlineAlertsTopic()
            try {
                FirebaseApp.getInstance()
                FirebaseMessaging.getInstance().getToken()
                    .addOnSuccessListener { token ->
                        if (!token.isNullOrBlank()) {
                            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            val previous = prefs.getString(KEY_FCM_TOKEN, null)
                            prefs.edit {
                                if (previous != token) {
                                    putString(KEY_FCM_TOKEN, token)
                                }
                                remove(KEY_LAST_PUSH_ERROR)
                            }
                            uploadTokenToFirestore(context.applicationContext, token) { _, _ ->
                                onComplete?.invoke()
                            }
                        } else {
                            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
                                putString(KEY_LAST_PUSH_ERROR, "FCM token unavailable")
                            }
                            onComplete?.invoke()
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "FCM token fetch notice: ${e.message}")
                        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
                            putString(KEY_LAST_PUSH_ERROR, e.message ?: "Unable to fetch FCM token")
                        }
                        onComplete?.invoke()
                    }
            } catch (e: Exception) {
                Log.w(TAG, "FirebaseMessaging not initialized for token sync: ${e.message}")
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
                    putString(KEY_LAST_PUSH_ERROR, e.message ?: "Firebase Messaging unavailable")
                }
                onComplete?.invoke()
            }
        }

        /**
         * Returns the active interest topic subscription state for UI display.
         */
        fun getActiveInterestTopicStatus(context: Context): FcmInterestTopicStatus {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return FcmInterestTopicStatus(
                masterEnabled = sp.getBoolean(KEY_MASTER_ENABLED, true),
                schemesEnabled = sp.getBoolean(KEY_SUBSCRIBED_SCHEMES, true),
                examsEnabled = sp.getBoolean(KEY_SUBSCRIBED_EXAMS, true),
                scholarshipsEnabled = sp.getBoolean(KEY_SUBSCRIBED_SCHOLARSHIPS, true),
                stateTopic = sp.getString(KEY_CURRENT_STATE_TOPIC, "state_all_india") ?: "state_all_india",
                educationTopic = sp.getString(KEY_CURRENT_EDU_TOPIC, "edu_all") ?: "edu_all",
                onlySavedReminders = sp.getBoolean(KEY_ONLY_SAVED, false)
            )
        }

        /**
         * Builds a read-only diagnostics snapshot for Alerts Settings UI.
         */
        fun getPushDiagnosticsSnapshot(
            context: Context,
            hasNotificationPermission: Boolean,
            isBackgroundSyncScheduled: Boolean = true
        ): PushDiagnosticsState {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val token = sp.getString(KEY_FCM_TOKEN, null)?.takeIf { it.isNotBlank() }
            val status = getActiveInterestTopicStatus(context)
            return PushDiagnosticsState(
                hasNotificationPermission = hasNotificationPermission,
                fcmToken = token,
                maskedToken = maskToken(token),
                isTokenSyncedToCloud = token != null && sp.getBoolean(KEY_TOKEN_SYNCED_TO_CLOUD, false),
                lastTokenSyncAtMillis = sp.getLong(KEY_TOKEN_SYNC_TIME, 0L),
                lastPushError = sp.getString(KEY_LAST_PUSH_ERROR, null)?.takeIf { it.isNotBlank() },
                activeTopicCount = countActiveTopics(status),
                isBackgroundSyncScheduled = isBackgroundSyncScheduled,
                isRefreshing = false
            )
        }

        /**
         * Pure helper to compute how many FCM topics are currently active for this device.
         */
        fun countActiveTopics(status: FcmInterestTopicStatus): Int {
            if (!status.masterEnabled) return 0
            var count = 3 // all_students, deadline_alerts, state topic
            if (status.schemesEnabled) count += 1
            if (status.examsEnabled) count += 1
            if (status.scholarshipsEnabled) count += 1
            val eduTopicsCount = status.educationTopic
                .split(",")
                .count { it.isNotBlank() }
                .coerceAtLeast(1)
            count += eduTopicsCount
            return count
        }

        /**
         * Pure helper to mask long FCM registration tokens for privacy-safe diagnostics display.
         */
        fun maskToken(token: String?): String {
            val clean = token?.trim().orEmpty()
            if (clean.isEmpty()) return ""
            if (clean.length <= 16) {
                return "${clean.take(4)}••••${clean.takeLast(4)}"
            }
            return "${clean.take(10)}••••••${clean.takeLast(8)}"
        }

        /**
         * Pure helper to resolve localized Hindi/English title & body from FCM notification/data payloads.
         */
        fun resolvePushPayloadCopy(
            data: Map<String, String>,
            notificationTitle: String?,
            notificationBody: String?,
            category: String,
            isHindi: Boolean
        ): Pair<String, String> {
            val catUpper = category.uppercase()
            val rawTitle = if (isHindi) {
                data["title_hi"]?.takeIf { it.isNotBlank() }
                    ?: notificationTitle?.takeIf { it.isNotBlank() }
                    ?: data["title"]?.takeIf { it.isNotBlank() }
                    ?: when (catUpper) {
                        "SCHEME" -> "📢 नई सरकारी योजना अपडेट"
                        "EXAM" -> "🎯 प्रतियोगी परीक्षा अलर्ट"
                        "SCHOLARSHIP" -> "🎓 छात्रवृत्ति अवसर"
                        "DEADLINE" -> "⏰ आवेदन अंतिम तिथि अनुस्मारक"
                        else -> "📢 Yuvapanel Alert"
                    }
            } else {
                data["title_en"]?.takeIf { it.isNotBlank() }
                    ?: notificationTitle?.takeIf { it.isNotBlank() }
                    ?: data["title"]?.takeIf { it.isNotBlank() }
                    ?: when (catUpper) {
                        "SCHEME" -> "📢 New Government Scheme Update"
                        "EXAM" -> "🎯 Competitive Exam Alert"
                        "SCHOLARSHIP" -> "🎓 Scholarship Opportunity"
                        "DEADLINE" -> "⏰ Application Deadline Reminder"
                        else -> "📢 Yuvapanel Alert"
                    }
            }

            val rawBody = if (isHindi) {
                data["message_hi"]?.takeIf { it.isNotBlank() }
                    ?: notificationBody?.takeIf { it.isNotBlank() }
                    ?: data["message"]?.takeIf { it.isNotBlank() }
                    ?: data["body"]?.takeIf { it.isNotBlank() }
                    ?: "आपके लिए नया अपडेट उपलब्ध है। विवरण देखने हेतु टैप करें।"
            } else {
                data["message_en"]?.takeIf { it.isNotBlank() }
                    ?: notificationBody?.takeIf { it.isNotBlank() }
                    ?: data["message"]?.takeIf { it.isNotBlank() }
                    ?: data["body"]?.takeIf { it.isNotBlank() }
                    ?: "A new update is available for you. Tap to view full details."
            }

            return rawTitle.replace("YUVAPANEL", "Yuvapanel") to rawBody.replace("YUVAPANEL", "Yuvapanel")
        }

        /**
         * Synchronizes all currently saved schemes and exams to ensure deadline push topics are active.
         */
        fun syncSavedTopics(savedListingIds: List<String>) {
            subscribeTopic(TOPIC_ALL_STUDENTS)
            subscribeTopic(TOPIC_DEADLINE_ALERTS)
            for (id in savedListingIds) {
                subscribeToSchemeDeadline(id)
            }
        }

        /**
         * Uploads device registration token to Firebase Realtime Database for backend push delivery.
         */
        fun uploadTokenToFirestore(
            context: Context,
            token: String,
            onResult: ((Boolean, String?) -> Unit)? = null
        ) {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            try {
                val db = com.example.data.sync.RealtimeDatabaseSyncManager.getDatabaseInstance(context)
                if (db == null) {
                    sp.edit {
                        putBoolean(KEY_TOKEN_SYNCED_TO_CLOUD, false)
                        putString(KEY_LAST_PUSH_ERROR, "Realtime Database not ready")
                    }
                    onResult?.invoke(false, "Realtime Database not ready")
                    return
                }
                val safeTokenKey = token.replace(Regex("[.#$\\[\\]/]"), "_")
                val tokenData = hashMapOf<String, Any>(
                    "token" to safeTokenKey,
                    "updatedAt" to com.google.firebase.database.ServerValue.TIMESTAMP,
                    "platform" to "android"
                )
                db.reference.child("fcm_tokens").child(safeTokenKey).setValue(tokenData)
                    .addOnSuccessListener {
                        Log.d(TAG, "FCM token registered in Firebase Realtime Database")
                        sp.edit {
                            putBoolean(KEY_TOKEN_SYNCED_TO_CLOUD, true)
                            putLong(KEY_TOKEN_SYNC_TIME, System.currentTimeMillis())
                            remove(KEY_LAST_PUSH_ERROR)
                        }
                        onResult?.invoke(true, null)
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "FCM token Realtime Database registration note: ${e.message}")
                        sp.edit {
                            putBoolean(KEY_TOKEN_SYNCED_TO_CLOUD, false)
                            putString(KEY_LAST_PUSH_ERROR, e.message ?: "Realtime Database token registration pending")
                        }
                        onResult?.invoke(false, e.message)
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Firebase Realtime Database not ready for token registration: ${e.message}")
                sp.edit {
                    putBoolean(KEY_TOKEN_SYNCED_TO_CLOUD, false)
                    putString(KEY_LAST_PUSH_ERROR, e.message ?: "Realtime Database not ready")
                }
                onResult?.invoke(false, e.message)
            }
        }
    }
}

data class FcmInterestTopicStatus(
    val masterEnabled: Boolean,
    val schemesEnabled: Boolean,
    val examsEnabled: Boolean,
    val scholarshipsEnabled: Boolean,
    val stateTopic: String,
    val educationTopic: String,
    val onlySavedReminders: Boolean
)

data class PushDiagnosticsState(
    val hasNotificationPermission: Boolean = true,
    val fcmToken: String? = null,
    val maskedToken: String = "",
    val isTokenSyncedToCloud: Boolean = false,
    val lastTokenSyncAtMillis: Long = 0L,
    val lastPushError: String? = null,
    val activeTopicCount: Int = 0,
    val isBackgroundSyncScheduled: Boolean = true,
    val isRefreshing: Boolean = false
)
