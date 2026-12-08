package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AccountDeletionResult
import com.example.data.auth.AdminCloudAuthState
import com.example.data.auth.FirebaseAuthManager
import com.example.data.local.AppDatabase
import com.example.data.local.AppNotificationEntity
import com.example.data.local.ListingEntity
import com.example.data.local.NotificationPrefEntity
import com.example.data.local.UserProfileEntity
import com.example.data.repository.LabhXRepository
import com.example.data.sync.CloudWriteResult
import com.example.data.sync.SyncState
import com.example.util.NotificationEligibilityFilter
import com.example.util.NotificationHelper
import com.example.util.PushDiagnosticsState
import com.example.util.YuvapanelFirebaseMessagingService
import com.example.worker.BackgroundListingsSyncWorker
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FilterState(
    val category: String = "ALL", // ALL, SCHEME, EXAM, SCHOLARSHIP
    val state: String = "All India",
    val educationLevel: String = "All",
    val reservationCategory: String = "All",
    val gender: String = "All",
    val sortBy: String = "DEADLINE" // NEWEST, DEADLINE, A_TO_Z
)

typealias YuvapanelViewModel = LabhXViewModel

class LabhXViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LabhXRepository(application, AppDatabase.getInstance(application))
    val firebaseAuthManager = com.example.data.auth.FirebaseAuthManager()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeTab = MutableStateFlow(0) // 0: Schemes, 1: Exams, 2: Scholarships
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    private val _userProfile = MutableStateFlow(UserProfileEntity())
    val userProfile: StateFlow<UserProfileEntity> = _userProfile.asStateFlow()

    private val _notificationPrefs = MutableStateFlow(NotificationPrefEntity())
    val notificationPrefs: StateFlow<NotificationPrefEntity> = _notificationPrefs.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _unsaveConfirmItem = MutableStateFlow<ListingEntity?>(null)
    val unsaveConfirmItem: StateFlow<ListingEntity?> = _unsaveConfirmItem.asStateFlow()

    private val _showInterstitial = MutableStateFlow(false)
    val showInterstitial: StateFlow<Boolean> = _showInterstitial.asStateFlow()

    // Deep link navigation from notification clicks
    private val _targetListingDetailId = MutableStateFlow<String?>(null)
    val targetListingDetailId: StateFlow<String?> = _targetListingDetailId.asStateFlow()

    // Admin Cloud Verification (Google Sign-In strictly inside Admin Panel)
    val adminCloudAuthState: StateFlow<AdminCloudAuthState> = firebaseAuthManager
        .observeAdminAuthState()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = firebaseAuthManager.getCurrentAdminCloudAuthState()
        )

    private val _isAdminGoogleSigningIn = MutableStateFlow(false)
    val isAdminGoogleSigningIn: StateFlow<Boolean> = _isAdminGoogleSigningIn.asStateFlow()

    private val _adminAuthError = MutableStateFlow<String?>(null)
    val adminAuthError: StateFlow<String?> = _adminAuthError.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _pushDiagnostics = MutableStateFlow(buildPushDiagnosticsSnapshot())
    val pushDiagnostics: StateFlow<PushDiagnosticsState> = _pushDiagnostics.asStateFlow()

    // Developer Mode (unlocked via 7-tap version footer in Profile Settings)
    private val devModePrefs = application.getSharedPreferences(
        "yuvapanel_developer_prefs",
        android.content.Context.MODE_PRIVATE
    )
    private val _isDeveloperModeEnabled = MutableStateFlow(
        devModePrefs.getBoolean("developer_mode_enabled", false)
    )
    val isDeveloperModeEnabled: StateFlow<Boolean> = _isDeveloperModeEnabled.asStateFlow()

    private val _appCheckDiagnostics = MutableStateFlow(
        com.example.util.getAppCheckDiagnostics(application)
    )
    val appCheckDiagnostics: StateFlow<com.example.util.AppCheckDiagnosticsState> = _appCheckDiagnostics.asStateFlow()

    private val recentAlertTimestamps = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun buildPushDiagnosticsSnapshot(isRefreshing: Boolean = false): PushDiagnosticsState {
        return YuvapanelFirebaseMessagingService.getPushDiagnosticsSnapshot(
            context = getApplication(),
            hasNotificationPermission = hasNotificationPermission(),
            isBackgroundSyncScheduled = true
        ).copy(isRefreshing = isRefreshing)
    }

    fun refreshPushDiagnostics(userInitiated: Boolean = false) {
        val isHi = _userProfile.value.preferredLanguage == "HI"
        if (userInitiated) {
            _pushDiagnostics.value = buildPushDiagnosticsSnapshot(isRefreshing = true)
        }
        BackgroundListingsSyncWorker.schedulePeriodicSync(getApplication())
        YuvapanelFirebaseMessagingService.syncUserInterestTopics(
            context = getApplication(),
            prefs = _notificationPrefs.value,
            profile = _userProfile.value
        )
        YuvapanelFirebaseMessagingService.syncCurrentTokenAndTopics(getApplication()) {
            val updated = buildPushDiagnosticsSnapshot(isRefreshing = false)
            _pushDiagnostics.value = updated
            if (userInitiated) {
                _toastMessage.value = when {
                    !updated.fcmToken.isNullOrBlank() && updated.isTokenSyncedToCloud ->
                        if (isHi) "✅ FCM टोकन और क्लाउड पुश सेटिंग्स सिंक हो गई हैं।" else "✅ FCM token & push topics synced with Cloud."
                    !updated.fcmToken.isNullOrBlank() ->
                        if (isHi) "🔄 FCM टोकन रीफ़्रेश हुआ; क्लाउड सिंक लंबित है।" else "🔄 FCM token refreshed; cloud registration pending."
                    else ->
                        if (isHi) "ℹ️ Google Play Services उपलब्ध होने पर FCM टोकन स्वतः पंजीकृत होगा।" else "ℹ️ FCM token will register automatically once Play Services connects."
                }
            }
        }
        if (!userInitiated) {
            _pushDiagnostics.value = buildPushDiagnosticsSnapshot(isRefreshing = false)
        }
    }

    fun navigateToDetail(listingId: String?) {
        _targetListingDetailId.value = listingId
    }

    fun setAdminGoogleSigningIn(loading: Boolean) {
        _isAdminGoogleSigningIn.value = loading
        if (loading) {
            _adminAuthError.value = null
        }
    }

    fun setAdminAuthError(error: String?) {
        _adminAuthError.value = error
        _isAdminGoogleSigningIn.value = false
    }

    fun verifyAdminWithGoogleIdToken(idToken: String) {
        viewModelScope.launch {
            _isAdminGoogleSigningIn.value = true
            _adminAuthError.value = null
            val result = firebaseAuthManager.signInAdminWithGoogleIdToken(idToken)
            result.onSuccess { authState ->
                when (authState) {
                    is AdminCloudAuthState.VerifiedAdmin -> {
                        _toastMessage.value = "✅ Admin Verified (${authState.email})! अब नई लिस्टिंग और अलर्ट ऑनलाइन पब्लिश होंगे।"
                        repository.syncAdminCloudPending()
                    }
                    is AdminCloudAuthState.UnauthorizedAccount -> {
                        _adminAuthError.value =
                            "केवल ${FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL} ही ऑनलाइन पब्लिश कर सकता है (वर्तमान ईमेल: ${authState.email})।"
                    }
                    AdminCloudAuthState.Unverified -> {
                        _adminAuthError.value = "Admin Google verification पूरा नहीं हो सका। कृपया पुनः प्रयास करें।"
                    }
                }
            }.onFailure { error ->
                val rawMessage = error.localizedMessage ?: error.message ?: ""
                val isAppCheckError = rawMessage.contains("App Check", ignoreCase = true) ||
                    rawMessage.contains("INVALID_APP_CREDENTIAL", ignoreCase = true) ||
                    rawMessage.contains("app_check", ignoreCase = true)
                val isOAuthAudienceError = rawMessage.contains("audience", ignoreCase = true) ||
                    rawMessage.contains("INVALID_IDP_RESPONSE", ignoreCase = true)

                if (isAppCheckError) {
                    refreshAppCheckDiagnostics()
                    com.example.util.testLiveAppCheckToken(getApplication()) { _, _ ->
                        refreshAppCheckDiagnostics()
                    }
                    _adminAuthError.value =
                        "Firebase App Check टोकन अमान्य है! समाधान: Firebase Console → App Check → APIs में 'Firebase Authentication' को Unenforce करें, या नीचे दिख रहा Debug UUID → App Check → Manage debug tokens में जोड़ें।"
                } else if (isOAuthAudienceError) {
                    _adminAuthError.value =
                        "Google OAuth Token अमान्य है: Firebase Console → Authentication → Sign-in method → Google → Web SDK configuration में Web Client ID जांचें ($rawMessage)।"
                } else {
                    _adminAuthError.value = rawMessage.ifBlank {
                        "Admin Google verification विफल रहा।"
                    }
                }
            }
            _isAdminGoogleSigningIn.value = false
        }
    }

    fun signOutAdminCloud(context: android.content.Context) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    val credentialManager = androidx.credentials.CredentialManager.create(context)
                    credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
                } catch (_: Exception) {
                } finally {
                    firebaseAuthManager.signOut()
                }
            }
            _adminAuthError.value = null
            _toastMessage.value = "Admin Cloud सत्र साइन-आउट किया गया (अब लोकल मोड सक्रिय है)।"
        }
    }

    // Rate Limiting for Login & OTP
    private val authRateLimitPrefs = application.getSharedPreferences("yuvapanel_auth_rate_limit", android.content.Context.MODE_PRIVATE)

    private val _failedAuthAttempts = MutableStateFlow(authRateLimitPrefs.getInt("failed_attempts", 0))
    val failedAuthAttempts: StateFlow<Int> = _failedAuthAttempts.asStateFlow()

    private val _authLockoutUntilMillis = MutableStateFlow(authRateLimitPrefs.getLong("lockout_until", 0L))
    val authLockoutUntilMillis: StateFlow<Long> = _authLockoutUntilMillis.asStateFlow()

    private val _authCooldownRemainingSeconds = MutableStateFlow(0)
    val authCooldownRemainingSeconds: StateFlow<Int> = _authCooldownRemainingSeconds.asStateFlow()

    // Rate Limiting for Admin Listing Deletion: strictly 1 deletion per 2-hour window (7,200,000 ms)
    private val deletionRateLimitPrefs = application.getSharedPreferences("yuvapanel_admin_deletion_security", android.content.Context.MODE_PRIVATE)

    private val _nextAllowedDeleteTime = MutableStateFlow(deletionRateLimitPrefs.getLong("next_allowed_delete_time", 0L))
    val nextAllowedDeleteTime: StateFlow<Long> = _nextAllowedDeleteTime.asStateFlow()

    fun getRemainingDeletionCooldownMs(): Long {
        val now = System.currentTimeMillis()
        val nextAllowed = _nextAllowedDeleteTime.value
        return if (nextAllowed > now) nextAllowed - now else 0L
    }

    fun canDeleteListing(): Boolean {
        return getRemainingDeletionCooldownMs() <= 0L
    }

    // Network Connectivity & Offline Monitoring
    private val networkMonitor = com.example.util.NetworkMonitor(application)
    val networkStatus: StateFlow<com.example.util.NetworkStatus> = networkMonitor.networkStatusFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, networkMonitor.currentStatus())

    private val _isRetryingNetwork = MutableStateFlow(false)
    val isRetryingNetwork: StateFlow<Boolean> = _isRetryingNetwork.asStateFlow()

    private val _dismissedOfflineWarning = MutableStateFlow(false)
    val dismissedOfflineWarning: StateFlow<Boolean> = _dismissedOfflineWarning.asStateFlow()

    fun dismissOfflineWarning() {
        _dismissedOfflineWarning.value = true
    }

    fun resetOfflineWarning() {
        _dismissedOfflineWarning.value = false
    }

    fun retryNetworkConnection() {
        viewModelScope.launch {
            _isRetryingNetwork.value = true
            kotlinx.coroutines.delay(800)
            val status = networkMonitor.currentStatus()
            if (status != com.example.util.NetworkStatus.UNAVAILABLE) {
                _dismissedOfflineWarning.value = false
                val isHi = _userProfile.value.preferredLanguage == "HI"
                _toastMessage.value = if (isHi) "इंटरनेट कनेक्शन सक्रिय है! डेटा रीफ़्रेश हो रहा है..." else "Connected to internet! Refreshing data..."
                repository.initializeIfNeeded()
            } else {
                val isHi = _userProfile.value.preferredLanguage == "HI"
                _toastMessage.value = if (isHi) "इंटरनेट अभी भी उपलब्ध नहीं है। कृपया कनेक्शन जांचें।" else "Internet still not available. Please check connection."
            }
            _isRetryingNetwork.value = false
        }
    }

    init {
        startRateLimitTicker()
        // Sync current FCM token & subscribe to default broadcast and deadline topics
        YuvapanelFirebaseMessagingService.syncCurrentTokenAndTopics(getApplication()) {
            _pushDiagnostics.value = buildPushDiagnosticsSnapshot()
        }
        // Schedule 15-minute periodic WorkManager background sync for closed-app updates and deletions
        BackgroundListingsSyncWorker.schedulePeriodicSync(getApplication())

        // Synchronize FCM interest-based topics whenever profile or notification preferences update
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(repository.userProfile, repository.notificationPrefs) { profile, prefs ->
                if (profile != null && prefs != null) {
                    _userProfile.value = profile
                    _notificationPrefs.value = prefs
                    YuvapanelFirebaseMessagingService.syncUserInterestTopics(
                        context = getApplication(),
                        prefs = prefs,
                        profile = profile
                    )
                    _pushDiagnostics.value = buildPushDiagnosticsSnapshot(isRefreshing = _pushDiagnostics.value.isRefreshing)
                }
            }.collect { }
        }

        viewModelScope.launch {
            repository.initializeIfNeeded()
            // Start real-time Firestore sync, new listing alerts, deletion tombstones, and deadline push alerts
            repository.startRealtimeOnlineSync(
                onNewListingAlert = { listing ->
                    val appContext = getApplication<Application>()
                    val prefsSnapshot = NotificationEligibilityFilter.fromEntities(
                        _notificationPrefs.value,
                        _userProfile.value
                    )
                    if (!NotificationEligibilityFilter.shouldNotifyForListing(listing, prefsSnapshot)) {
                        return@startRealtimeOnlineSync
                    }
                    if (NotificationEligibilityFilter.hasAlreadyNotified(appContext, listing.id)) {
                        return@startRealtimeOnlineSync
                    }

                    val now = System.currentTimeMillis()
                    val lastNotified = recentAlertTimestamps[listing.id]
                    if (lastNotified != null && now - lastNotified < 30_000L) {
                        return@startRealtimeOnlineSync
                    }
                    recentAlertTimestamps[listing.id] = now
                    NotificationEligibilityFilter.markListingNotified(appContext, listing.id)

                    val isHi = _userProfile.value.preferredLanguage == "HI"
                    val title = if (isHi) {
                        "📢 नई लिस्टिंग: ${listing.titleHi.ifBlank { listing.title }}"
                    } else {
                        "📢 New Listing: ${listing.title}"
                    }
                    val message = if (isHi) {
                        "${listing.sourceName} द्वारा नई लिस्टिंग जोड़ी गई। अंतिम तिथि: ${listing.deadlineDate}"
                    } else {
                        "Added by ${listing.sourceName}. Last date: ${listing.deadlineDate}"
                    }
                    viewModelScope.launch {
                        repository.addNotification(
                            AppNotificationEntity(
                                title = title,
                                message = message,
                                category = listing.category,
                                targetListingId = listing.id
                            )
                        )
                    }
                    NotificationHelper.sendNotification(
                        context = appContext,
                        title = title,
                        message = message,
                        notificationId = (listing.id.hashCode() and 0x7FFFFFFF),
                        targetListingId = listing.id,
                        category = listing.category
                    )
                },
                onBroadcastAlert = { title, message, category, targetListingId ->
                    viewModelScope.launch {
                        val prefs = _notificationPrefs.value
                        if (!prefs.masterEnabled) return@launch

                        val isDeadline = category == "DEADLINE"
                        if (!isDeadline && !targetListingId.isNullOrBlank()) {
                            val now = System.currentTimeMillis()
                            val lastNotified = recentAlertTimestamps[targetListingId]
                            if (lastNotified != null && now - lastNotified < 30_000L) {
                                return@launch
                            }
                            recentAlertTimestamps[targetListingId] = now
                        }

                        // If user enabled 'onlySavedReminders', verify if this item is in user's saved list
                        if (prefs.onlySavedReminders && !targetListingId.isNullOrBlank()) {
                            val isSaved = repository.getListingDirect(targetListingId)?.isSaved == true
                            if (!isSaved) return@launch
                        }

                        repository.addNotification(
                            AppNotificationEntity(
                                title = title,
                                message = message,
                                category = category,
                                targetListingId = targetListingId,
                                timestamp = System.currentTimeMillis()
                            )
                        )
                        NotificationHelper.sendNotification(
                            context = getApplication(),
                            title = title,
                            message = message,
                            targetListingId = targetListingId,
                            category = category,
                            isDeadlineUrgent = isDeadline
                        )
                    }
                },
                onListingsRemoved = { removedIds ->
                    if (_targetListingDetailId.value in removedIds) {
                        _targetListingDetailId.value = null
                    }
                }
            )
        }
        viewModelScope.launch {
            repository.savedListings.collect { saved ->
                if (saved.isNotEmpty()) {
                    // Automatically synchronize FCM topics for all saved schemes/exams
                    com.example.util.YuvapanelFirebaseMessagingService.syncSavedTopics(saved.map { it.id })
                    // Check upcoming deadlines and notify based on user preferences
                    checkUpcomingDeadlinesForSavedItems(saved, _notificationPrefs.value)
                }
            }
        }
    }

    val allListings: StateFlow<List<ListingEntity>> = repository.allListings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedListings: StateFlow<List<ListingEntity>> = repository.savedListings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncState: StateFlow<SyncState> = repository.syncState

    val notifications: StateFlow<List<AppNotificationEntity>> = repository.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSearches = repository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Combined filtered listings for current category chip, search, and filter criteria
    val filteredListings: StateFlow<List<ListingEntity>> = combine(
        allListings,
        _filterState,
        _searchQuery
    ) { listings, filter, query ->
        applyListingFilters(listings, filter, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Trending & Deadline Near items for current category chip
    val trendingListings: StateFlow<List<ListingEntity>> = combine(
        allListings,
        _filterState
    ) { listings, filter ->
        applyTrendingFilters(listings, filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectCategoryFilter(category: String) {
        val normalized = category.uppercase()
        _filterState.value = _filterState.value.copy(category = normalized)
        _activeTab.value = when (normalized) {
            "SCHEME" -> 0
            "EXAM" -> 1
            "SCHOLARSHIP" -> 2
            else -> 0
        }
    }

    fun setActiveTab(index: Int) {
        _activeTab.value = index
        val mappedCategory = when (index) {
            0 -> "SCHEME"
            1 -> "EXAM"
            2 -> "SCHOLARSHIP"
            else -> "ALL"
        }
        _filterState.value = _filterState.value.copy(category = mappedCategory)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun executeSearch(query: String) {
        val trimmed = query.trim()
        _searchQuery.value = trimmed
        if (trimmed.isNotBlank()) {
            viewModelScope.launch {
                val currentCategory = _filterState.value.category
                val count = allListings.value.count { item ->
                    item.title.contains(trimmed, ignoreCase = true) ||
                    item.titleHi.contains(trimmed, ignoreCase = true) ||
                    item.description.contains(trimmed, ignoreCase = true) ||
                    item.descriptionHi.contains(trimmed, ignoreCase = true) ||
                    item.sourceName.contains(trimmed, ignoreCase = true)
                }
                repository.saveSearchQuery(trimmed, currentCategory, count)
            }
        }
    }

    companion object {
        fun applyListingFilters(
            listings: List<ListingEntity>,
            filter: FilterState,
            query: String
        ): List<ListingEntity> {
            return listings.filter { item ->
                val matchCategory = if (filter.category.equals("ALL", ignoreCase = true)) {
                    true
                } else {
                    item.category.equals(filter.category, ignoreCase = true)
                }

                val matchState = filter.state == "All India" ||
                        item.state.equals("All India", ignoreCase = true) ||
                        item.state.contains(filter.state, ignoreCase = true)

                val matchEdu = filter.educationLevel == "All" ||
                        item.educationLevel.contains(filter.educationLevel, ignoreCase = true) ||
                        com.example.util.EducationEligibilityHelper.isEducationEligible(
                            filter.educationLevel,
                            item.educationLevel
                        )

                val matchReservation = filter.reservationCategory == "All" ||
                        item.reservationCategory.equals("All", ignoreCase = true) ||
                        item.reservationCategory.contains(filter.reservationCategory, ignoreCase = true)

                val matchGender = filter.gender == "All" ||
                        item.gender.equals("All", ignoreCase = true) ||
                        item.gender.equals(filter.gender, ignoreCase = true)

                val matchQuery = if (query.isBlank()) true else {
                    item.title.contains(query, ignoreCase = true) ||
                            item.titleHi.contains(query, ignoreCase = true) ||
                            item.description.contains(query, ignoreCase = true) ||
                            item.descriptionHi.contains(query, ignoreCase = true) ||
                            item.sourceName.contains(query, ignoreCase = true)
                }

                matchCategory && matchState && matchEdu && matchReservation && matchGender && matchQuery
            }.let { list ->
                when (filter.sortBy) {
                    "DEADLINE" -> list.sortedBy { it.daysRemaining }
                    "NEWEST" -> list.sortedByDescending { it.createdAt }
                    "A_TO_Z" -> list.sortedBy { it.title }
                    else -> list
                }
            }
        }

        fun applyTrendingFilters(
            listings: List<ListingEntity>,
            filter: FilterState
        ): List<ListingEntity> {
            return listings.filter { item ->
                val matchCategory = filter.category.equals("ALL", ignoreCase = true) ||
                        item.category.equals(filter.category, ignoreCase = true)
                matchCategory && (item.daysRemaining <= 7 || item.isTrending)
            }.sortedBy { it.daysRemaining }
        }
    }

    fun deleteSearchQuery(query: String) {
        viewModelScope.launch {
            repository.deleteSearchQuery(query)
        }
    }

    fun deleteSearchHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteSearchById(id)
        }
    }

    fun updateFilters(newFilter: FilterState) {
        _filterState.value = newFilter
    }

    fun resetFilters() {
        _filterState.value = FilterState()
        _searchQuery.value = ""
    }

    fun toggleBookmark(item: ListingEntity) {
        if (item.isSaved) {
            // Prompt confirmation to prevent accidental unsave
            _unsaveConfirmItem.value = item
        } else {
            viewModelScope.launch {
                val userId = firebaseAuthManager.currentUserId
                    ?: _userProfile.value.userEmail.ifBlank {
                        _userProfile.value.phoneNumber.ifBlank { "user_${_userProfile.value.id}" }
                    }
                repository.toggleBookmark(item.id, false, userId)
                // Subscribe to FCM topic for targeted push notifications before deadline
                com.example.util.YuvapanelFirebaseMessagingService.subscribeToSchemeDeadline(item.id)
                _toastMessage.value = if (_userProfile.value.preferredLanguage == "HI")
                    "🔔 सहेजा गया! अंतिम तिथि से पहले आपको FCM पुश अलर्ट मिलेंगे।"
                else
                    "🔔 Saved! You will receive FCM push alerts before the deadline."
            }
        }
    }

    fun confirmUnsave(item: ListingEntity) {
        viewModelScope.launch {
            val userId = firebaseAuthManager.currentUserId
                ?: _userProfile.value.userEmail.ifBlank {
                    _userProfile.value.phoneNumber.ifBlank { "user_${_userProfile.value.id}" }
                }
            repository.toggleBookmark(item.id, true, userId)
            // Unsubscribe from FCM topic
            com.example.util.YuvapanelFirebaseMessagingService.unsubscribeFromSchemeDeadline(item.id)
            _unsaveConfirmItem.value = null
            _toastMessage.value = if (_userProfile.value.preferredLanguage == "HI")
                "सहेजी गई सूची से हटाया गया" else "Removed from Bookmarks"
        }
    }

    fun syncSavedWithCloud() {
        viewModelScope.launch {
            val userId = firebaseAuthManager.currentUserId
                ?: _userProfile.value.userEmail.ifBlank {
                    _userProfile.value.phoneNumber.ifBlank { "user_${_userProfile.value.id}" }
                }
            repository.syncAllSavedWithCloud(userId)
        }
    }

    fun cancelUnsave() {
        _unsaveConfirmItem.value = null
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun setPreferredLanguage(lang: String) {
        val updated = _userProfile.value.copy(preferredLanguage = lang)
        _userProfile.value = updated
        viewModelScope.launch {
            repository.saveUserProfile(updated)
        }
    }

    fun completeOnboarding(state: String, eduLevel: String, category: String, gender: String) {
        val updated = _userProfile.value.copy(
            isOnboarded = true,
            selectedState = state,
            selectedEducationLevel = eduLevel,
            selectedReservationCategory = category,
            selectedGender = gender
        )
        _userProfile.value = updated
        // Auto-apply profile to filter
        _filterState.value = _filterState.value.copy(
            state = if (state == "All India") "All India" else state,
            educationLevel = if (eduLevel == "All") "All" else eduLevel,
            reservationCategory = if (category == "All") "All" else category,
            gender = if (gender == "All") "All" else gender
        )
        viewModelScope.launch {
            repository.saveUserProfile(updated)
            com.example.util.YuvapanelFirebaseMessagingService.syncUserInterestTopics(
                context = getApplication(),
                prefs = _notificationPrefs.value,
                profile = updated
            )
        }
    }

    fun skipOnboarding() {
        val updated = _userProfile.value.copy(isOnboarded = true)
        _userProfile.value = updated
        viewModelScope.launch {
            repository.saveUserProfile(updated)
        }
    }

    private fun startRateLimitTicker() {
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val lockoutUntil = _authLockoutUntilMillis.value
                if (lockoutUntil > now) {
                    val remaining = ((lockoutUntil - now + 999L) / 1000L).toInt()
                    _authCooldownRemainingSeconds.value = remaining
                } else {
                    if (_authCooldownRemainingSeconds.value > 0 || _failedAuthAttempts.value >= 3) {
                        _authCooldownRemainingSeconds.value = 0
                        _failedAuthAttempts.value = 0
                        _authLockoutUntilMillis.value = 0L
                        authRateLimitPrefs.edit {
                            putInt("failed_attempts", 0)
                            putLong("lockout_until", 0L)
                        }
                    }
                }
                kotlinx.coroutines.delay(1000L)
            }
        }
    }

    fun isAuthLockedOut(): Boolean {
        return _authCooldownRemainingSeconds.value > 0 || _authLockoutUntilMillis.value > System.currentTimeMillis()
    }

    fun recordFailedAuthAttempt(): Int {
        val now = System.currentTimeMillis()
        if (_authLockoutUntilMillis.value > now) {
            return 0
        }

        val newAttempts = _failedAuthAttempts.value + 1
        _failedAuthAttempts.value = newAttempts

        if (newAttempts >= 3) {
            val lockoutUntil = now + 60_000L // 1 minute lockout cooldown
            _authLockoutUntilMillis.value = lockoutUntil
            _authCooldownRemainingSeconds.value = 60
            authRateLimitPrefs.edit {
                putInt("failed_attempts", newAttempts)
                putLong("lockout_until", lockoutUntil)
            }
            return 0
        } else {
            authRateLimitPrefs.edit {
                putInt("failed_attempts", newAttempts)
            }
            return 3 - newAttempts
        }
    }

    fun resetAuthRateLimiter() {
        _failedAuthAttempts.value = 0
        _authLockoutUntilMillis.value = 0L
        _authCooldownRemainingSeconds.value = 0
        authRateLimitPrefs.edit {
            putInt("failed_attempts", 0)
            putLong("lockout_until", 0L)
        }
    }

    fun authenticateUser(
        email: String = "",
        name: String = "",
        firebaseUid: String = "",
        phone: String = "",
        onComplete: () -> Unit = {}
    ) {
        resetAuthRateLimiter()
        val updated = _userProfile.value.copy(
            phoneNumber = phone,
            userEmail = email,
            userName = name,
            isAuthenticated = true,
            isAuthSkipped = false
        )
        _userProfile.value = updated
        viewModelScope.launch {
            repository.saveUserProfile(updated)
            _toastMessage.value = if (updated.preferredLanguage == "HI") "लॉगिन सफल हुआ!" else "Login successful!"
            val syncUserId = firebaseUid.ifBlank { email.ifBlank { phone.ifBlank { "user_${updated.id}" } } }
            repository.syncAllSavedWithCloud(syncUserId)
            onComplete()
        }
    }

    fun skipAuth(onComplete: () -> Unit = {}) {
        val updated = _userProfile.value.copy(isAuthSkipped = true)
        _userProfile.value = updated
        viewModelScope.launch {
            repository.saveUserProfile(updated)
            onComplete()
        }
    }

    fun logoutUser(context: android.content.Context? = null, onComplete: () -> Unit = {}) {
        val updated = _userProfile.value.copy(
            phoneNumber = "",
            userEmail = "",
            userName = "",
            isAuthenticated = false,
            isAuthSkipped = false
        )
        _userProfile.value = updated
        viewModelScope.launch {
            withContext(NonCancellable) {
                if (context != null) {
                    try {
                        val credentialManager = androidx.credentials.CredentialManager.create(context)
                        credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
                    } catch (_: Exception) {
                    }
                }
                firebaseAuthManager.signOut()
            }
            repository.saveUserProfile(updated)
            _toastMessage.value = if (updated.preferredLanguage == "HI") "सफलतापूर्वक लॉगआउट किया गया" else "Logged out successfully"
            onComplete()
        }
    }

    fun deleteAccountAndData(
        context: android.content.Context,
        onComplete: () -> Unit = {}
    ) {
        if (_isDeletingAccount.value) return
        val isHi = _userProfile.value.preferredLanguage == "HI"
        _isDeletingAccount.value = true

        viewModelScope.launch {
            try {
                val previouslySavedIds = savedListings.value.map { it.id }
                for (listingId in previouslySavedIds) {
                    com.example.util.YuvapanelFirebaseMessagingService.unsubscribeFromSchemeDeadline(listingId)
                }

                // 1. Delete Cloud Firestore /users/{uid} docs (while Firebase Auth session is still active)
                //    and wipe all local user tables (bookmarks, searches, notifications, profile, prefs).
                val dataResult = repository.deleteAllUserData()

                // 2. Delete current Firebase Auth user account if signed in
                val authDeletionResult = firebaseAuthManager.deleteCurrentFirebaseAccount()

                // 3. Clear Credential Manager session and local security/deadline preferences
                withContext(NonCancellable) {
                    try {
                        val credentialManager = androidx.credentials.CredentialManager.create(context)
                        credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
                    } catch (_: Exception) {
                    } finally {
                        firebaseAuthManager.signOut()
                    }
                }
                resetAuthRateLimiter()
                context.getSharedPreferences("yuvapanel_deadline_prefs", android.content.Context.MODE_PRIVATE)
                    .edit { clear() }

                val freshProfile = UserProfileEntity()
                val freshPrefs = NotificationPrefEntity()
                _userProfile.value = freshProfile
                _notificationPrefs.value = freshPrefs
                _filterState.value = FilterState()
                _searchQuery.value = ""
                _targetListingDetailId.value = null
                _adminAuthError.value = null

                _toastMessage.value = when {
                    authDeletionResult is AccountDeletionResult.RequiresRecentLogin -> {
                        if (isHi)
                            "लोकल व क्लाउड डेटा हटाया गया। Google/Firebase लॉगिन खाता हटाने के लिए हाल ही में साइन-इन आवश्यक है या shravanchute68@gmail.com पर लिखें।"
                        else
                            "Local & cloud user data deleted. Re-sign-in is required to remove the Firebase login record, or contact shravanchute68@gmail.com."
                    }
                    authDeletionResult is AccountDeletionResult.Failure -> {
                        if (isHi)
                            "लोकल डेटा हटाया गया, लेकिन क्लाउड खाता डिलीट करने में त्रुटि: ${authDeletionResult.message}"
                        else
                            "Local data cleared, cloud account deletion issue: ${authDeletionResult.message}"
                    }
                    dataResult.isFailure -> {
                        if (isHi)
                            "खाता व लोकल डेटा डिलीट किया गया (क्लाउड सिंक नोट: नेटवर्क जांचें)।"
                        else
                            "Account & local data deleted (check network if cloud records remain)."
                    }
                    else -> {
                        if (isHi)
                            "आपका खाता और सभी डेटा स्थायी रूप से डिलीट कर दिया गया है।"
                        else
                            "Your account and all user data have been permanently deleted."
                    }
                }
                onComplete()
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    fun updateNotificationPrefs(prefs: NotificationPrefEntity) {
        _notificationPrefs.value = prefs
        viewModelScope.launch {
            repository.saveNotificationPrefs(prefs)
            YuvapanelFirebaseMessagingService.syncUserInterestTopics(
                context = getApplication(),
                prefs = prefs,
                profile = _userProfile.value
            )
            _pushDiagnostics.value = buildPushDiagnosticsSnapshot(isRefreshing = _pushDiagnostics.value.isRefreshing)
        }
    }

    /**
     * Retrieves the current subscribed FCM interest topics for UI display.
     */
    fun getActiveFcmTopics(): com.example.util.FcmInterestTopicStatus {
        return com.example.util.YuvapanelFirebaseMessagingService.getActiveInterestTopicStatus(getApplication())
    }

    /**
     * Triggers a push notification test matching a specific user interest category (SCHEME, EXAM, SCHOLARSHIP, DEADLINE).
     * Demonstrates topic and interest filtering: if the user disabled notifications for this category,
     * informs the user that the alert was filtered out per their settings.
     */
    fun triggerInterestNotification(category: String) {
        val prefs = _notificationPrefs.value
        val profile = _userProfile.value
        val isHi = profile.preferredLanguage == "HI"

        if (!prefs.masterEnabled) {
            _toastMessage.value = if (isHi)
                "अलर्ट नहीं भेजा गया: मुख्य नोटिफिकेशन सेटिंग्स बंद हैं।"
            else
                "Alert skipped: Master notifications are turned off in settings."
            return
        }

        val isAllowed = when (category.uppercase()) {
            "SCHEME" -> prefs.schemesEnabled
            "EXAM" -> prefs.examsEnabled
            "SCHOLARSHIP" -> prefs.scholarshipsEnabled
            "DEADLINE" -> true
            else -> true
        }

        if (!isAllowed) {
            val catLabel = when (category.uppercase()) {
                "SCHEME" -> if (isHi) "सरकारी योजनाएं (Schemes)" else "Government Schemes"
                "EXAM" -> if (isHi) "प्रतियोगी परीक्षाएं (Exams)" else "Competitive Exams"
                "SCHOLARSHIP" -> if (isHi) "छात्रवृत्तियां (Scholarships)" else "Scholarships"
                else -> category
            }
            _toastMessage.value = if (isHi)
                "रुचि फ़िल्टर सक्रिय: आपने $catLabel अलर्ट बंद किया हुआ है।"
            else
                "Interest Filter Active: You have unsubscribed from $catLabel alerts."
            return
        }

        val (title, message, isUrgent) = when (category.uppercase()) {
            "SCHEME" -> Triple(
                if (isHi) "📢 नई योजना अपडेट: पीएम कौशल विकास योजना 4.0" else "📢 New Scheme Alert: PMKVY 4.0 Skill Training",
                if (isHi) "मुफ्त कौशल प्रशिक्षण एवं प्रमाणन शुरू। आपके राज्य (${profile.selectedState}) में आवेदन खुले हैं!" else "Free skill training & certification open now in your state (${profile.selectedState})!",
                false
            )
            "EXAM" -> Triple(
                if (isHi) "🎯 परीक्षा अलर्ट: SSC भर्ती 2026 अधिसूचना" else "🎯 Exam Alert: SSC Recruitment 2026 Notification",
                if (isHi) "14,000+ पदों हेतु आवेदन आमंत्रित (न्यूनतम 12वीं/स्नातक)। पदानुक्रम अनुसार आप (${profile.selectedEducationLevel}) इस भर्ती हेतु पूर्णतः पात्र हैं।" else "14,000+ vacancies announced (12th Pass & above). As per tier matching, you (${profile.selectedEducationLevel}) are fully eligible.",
                true
            )
            "SCHOLARSHIP" -> Triple(
                if (isHi) "🎓 छात्रवृत्ति अवसर: नेशनल स्कॉलरशिप पोर्टल (NSP) 2026" else "🎓 Scholarship Alert: National Scholarship Portal (NSP)",
                if (isHi) "उच्च शिक्षा हेतु प्रतिवर्ष ₹20,000 तक की वित्तीय सहायता उपलब्ध। आज ही आवेदन करें।" else "Up to ₹20,000 annual scholarship for higher studies. Apply online today.",
                false
            )
            else -> Triple(
                if (isHi) "⏰ अंतिम तिथि अनुस्मारक: UPSC सिविल सेवा प्रारंभिक परीक्षा" else "⏰ Urgent Deadline: UPSC Civil Services Prelims",
                if (isHi) "ऑनलाइन आवेदन करने के लिए केवल 3 दिन शेष हैं! पोर्टल बंद होने से पहले फॉर्म जमा करें।" else "Only 3 days remaining before registration portal closes! Submit application now.",
                true
            )
        }

        NotificationHelper.sendNotification(
            context = getApplication(),
            title = title,
            message = message,
            category = category.uppercase(),
            isDeadlineUrgent = isUrgent
        )

        viewModelScope.launch {
            repository.addNotification(
                AppNotificationEntity(
                    title = title,
                    message = message,
                    category = category.uppercase(),
                    timestamp = System.currentTimeMillis()
                )
            )
            _toastMessage.value = if (isHi)
                "FCM रुचि अलर्ट ट्रिगर हुआ: $category नोटिफिकेशन भेजा गया!"
            else
                "FCM Interest Alert Triggered: $category push sent!"
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch {
            repository.markNotificationAsRead(id)
        }
    }

    /**
     * Strictly Local On-Device Test Notification:
     * Fires only on the current user's local device and records in local database.
     * ZERO Firestore cloud broadcast, completely preventing spam across other users.
     */
    fun sendLocalDeviceTestNotification(title: String, message: String) {
        val isHi = _userProfile.value.preferredLanguage == "HI"
        NotificationHelper.sendNotification(
            context = getApplication(),
            title = title,
            message = message,
            isDeadlineUrgent = true
        )
        viewModelScope.launch {
            repository.addNotification(
                AppNotificationEntity(
                    title = title,
                    message = message,
                    category = "ALERT",
                    timestamp = System.currentTimeMillis()
                )
            )
            _toastMessage.value = if (isHi)
                "लोकल टेस्ट नोटिफिकेशन आपके फोन पर भेजा गया (केवल आपके डिवाइस पर)"
            else
                "Local test notification triggered on this device only"
        }
    }

    /**
     * Admin CMS Only: Broadcasts notification to all students across Cloud Firestore.
     */
    fun adminBroadcastGlobalNotification(title: String, message: String) {
        NotificationHelper.sendNotification(
            context = getApplication(),
            title = title,
            message = message,
            category = "GENERAL"
        )
        viewModelScope.launch {
            _toastMessage.value = when (val result = repository.broadcastNotification(title, message)) {
                CloudWriteResult.Success ->
                    "✅ ऑनलाइन ब्रॉडकास्ट सभी सक्रिय यूज़र्स को भेज दिया गया!"
                is CloudWriteResult.RequiresAdminAuth ->
                    if (result.currentEmail.isNullOrBlank()) {
                        "केवल लोकल डिवाइस पर भेजा गया। ऑनलाइन ब्रॉडकास्ट के लिए ऊपर Admin Verify (Google Sign-In) करें।"
                    } else {
                        "केवल ${FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL} ही ऑनलाइन ब्रॉडकास्ट भेज सकता है (वर्तमान ईमेल: ${result.currentEmail})।"
                    }
                is CloudWriteResult.Failure ->
                    "लोकल अलर्ट भेजा गया, लेकिन क्लाउड त्रुटि: ${result.message}"
            }
        }
    }

    @Deprecated("Use sendLocalDeviceTestNotification for user screens or adminBroadcastGlobalNotification for Admin CMS")
    fun sendTestNotification(title: String, message: String) {
        sendLocalDeviceTestNotification(title, message)
    }

    private val adFrequencyPrefs = application.getSharedPreferences(
        "yuvapanel_ad_frequency_prefs",
        android.content.Context.MODE_PRIVATE
    )
    private var detailExitCount = 0
    private var lastInterstitialShownAtMillis = adFrequencyPrefs.getLong("last_interstitial_shown_at", 0L)

    fun triggerInterstitialAd(
        isAdReady: Boolean = com.example.ui.components.AdMobManager.isInterstitialLoaded() &&
            !com.example.ui.components.AdMobManager.isEmulator(),
        nowMillis: Long = System.currentTimeMillis()
    ) {
        detailExitCount += 1
        if (!isAdReady) {
            if (!com.example.ui.components.AdMobManager.isEmulator()) {
                com.example.ui.components.AdMobManager.loadInterstitial(getApplication())
            }
            return
        }
        if (com.example.ui.components.AdMobManager.shouldShowInterstitialOnExit(
                detailExitCount = detailExitCount,
                lastShownAtMillis = lastInterstitialShownAtMillis,
                nowMillis = nowMillis
            )
        ) {
            _showInterstitial.value = true
        }
    }

    fun markInterstitialShown(nowMillis: Long = System.currentTimeMillis()) {
        lastInterstitialShownAtMillis = nowMillis
        adFrequencyPrefs.edit {
            putLong("last_interstitial_shown_at", nowMillis)
        }
    }

    fun dismissInterstitial() {
        _showInterstitial.value = false
    }

    // Admin CMS
    fun adminAddOrUpdateListing(listing: ListingEntity) {
        viewModelScope.launch {
            val result = repository.createOrUpdateListing(listing)
            val isHi = _userProfile.value.preferredLanguage == "HI"
            val title = if (isHi) {
                "📢 नई लिस्टिंग अपडेट: ${listing.titleHi.ifBlank { listing.title }}"
            } else {
                "📢 New Listing Update: ${listing.title}"
            }
            val message = if (isHi) {
                "${listing.sourceName} • अंतिम तिथि: ${listing.deadlineDate}"
            } else {
                "${listing.sourceName} • Deadline: ${listing.deadlineDate}"
            }
            NotificationHelper.sendNotification(
                context = getApplication(),
                title = title,
                message = message,
                notificationId = (listing.id.hashCode() and 0x7FFFFFFF),
                targetListingId = listing.id,
                category = listing.category
            )
            repository.addNotification(
                AppNotificationEntity(
                    title = title,
                    message = message,
                    category = listing.category,
                    targetListingId = listing.id,
                    timestamp = System.currentTimeMillis(),
                    isRead = true
                )
            )
            _toastMessage.value = when (result) {
                CloudWriteResult.Success ->
                    "✅ लिस्टिंग ऑनलाइन Cloud Firestore में पब्लिश हो गई! अब सभी यूज़र्स को दिखेगी व पुश अलर्ट सक्रिय है।"
                is CloudWriteResult.RequiresAdminAuth ->
                    if (result.currentEmail.isNullOrBlank()) {
                        "केवल लोकल में सेव हुआ। सभी यूज़र्स को ऑनलाइन दिखाने के लिए ऊपर Admin Verify (Google Sign-In) करें।"
                    } else {
                        "केवल लोकल में सेव हुआ: ऑनलाइन पब्लिश के लिए ${FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL} से साइन-इन करें।"
                    }
                is CloudWriteResult.Failure ->
                    "लोकल में सेव हुआ, लेकिन ऑनलाइन सिंक विफल: ${result.message}"
            }
        }
    }

    fun adminDeleteListing(id: String): Boolean {
        val remainingMs = getRemainingDeletionCooldownMs()
        if (remainingMs > 0L) {
            val totalSeconds = remainingMs / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            val timeFormatted = String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            _toastMessage.value = "सुरक्षा प्रतिबंध: 1 बार में सिर्फ 1 लिस्टिंग हटा सकते हैं। अगली लिस्टिंग के लिए $timeFormatted शेष है।"
            return false
        }

        viewModelScope.launch {
            if (_targetListingDetailId.value == id) {
                _targetListingDetailId.value = null
            }
            val result = repository.deleteListing(id)
            val nextAllowed = System.currentTimeMillis() + (2 * 60 * 60 * 1000L) // 2 Hours cooldown (7,200,000 ms)
            deletionRateLimitPrefs.edit { putLong("next_allowed_delete_time", nextAllowed) }
            _nextAllowedDeleteTime.value = nextAllowed
            _toastMessage.value = when (result) {
                CloudWriteResult.Success ->
                    "✅ लिस्टिंग स्थायी रूप से (ऐप और Cloud Firestore से) हटा दी गई। अगला डिलीट 2 घंटे बाद ही संभव होगा।"
                is CloudWriteResult.RequiresAdminAuth ->
                    "लिस्टिंग ऐप से हटा दी गई। Cloud से हटाने के लिए Admin Verify (${FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL}) करें।"
                is CloudWriteResult.Failure ->
                    "लिस्टिंग ऐप से हटा दी गई। ऑनलाइन सिंक बाक़ी है: ${result.message}"
            }
        }
        return true
    }

    fun sendTargetedDeadlineReminder(listing: ListingEntity) {
        viewModelScope.launch {
            val result = repository.broadcastDeadlineAlert(listing)
            val isHi = _userProfile.value.preferredLanguage == "HI"
            val title = if (isHi)
                "⏰ अंतिम तिथि अनुस्मारक: ${listing.titleHi.ifBlank { listing.title }}"
            else
                "⏰ Application Deadline Alert: ${listing.title}"
            val message = if (isHi)
                "${listing.sourceName} द्वारा: अंतिम तिथि ${listing.deadlineDate} है (${listing.daysRemaining} दिन शेष)। अभी आवेदन करें।"
            else
                "By ${listing.sourceName}: Last date is ${listing.deadlineDate} (${listing.daysRemaining} days left). Apply now."

            NotificationHelper.sendNotification(
                context = getApplication(),
                title = title,
                message = message,
                targetListingId = listing.id,
                isDeadlineUrgent = true
            )
            _toastMessage.value = when (result) {
                CloudWriteResult.Success ->
                    "✅ ${listing.title} के लिए ऑनलाइन डेडलाइन अलर्ट सभी यूज़र्स को भेजा गया!"
                is CloudWriteResult.RequiresAdminAuth ->
                    "केवल लोकल अलर्ट भेजा गया। सभी यूज़र्स को ऑनलाइन भेजने के लिए Admin Verify (Google Sign-In) करें।"
                is CloudWriteResult.Failure ->
                    "लोकल अलर्ट भेजा गया, लेकिन क्लाउड त्रुटि: ${result.message}"
            }
        }
    }

    private fun checkUpcomingDeadlinesForSavedItems(saved: List<ListingEntity>, prefs: NotificationPrefEntity) {
        if (!prefs.masterEnabled) return
        val context = getApplication<android.app.Application>()
        val sp = context.getSharedPreferences("yuvapanel_deadline_prefs", android.content.Context.MODE_PRIVATE)
        val todayStr = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())

        for (item in saved) {
            val days = item.daysRemaining
            if (days in 1..7) {
                val shouldAlert = (days == 7 && prefs.reminder7Days) ||
                        (days in 2..3 && prefs.reminder3Days) ||
                        (days == 1 && prefs.reminder1Day)
                if (shouldAlert) {
                    val alertKey = "notified_${item.id}_${days}d_$todayStr"
                    if (!sp.getBoolean(alertKey, false)) {
                        val isHi = _userProfile.value.preferredLanguage == "HI"
                        val title = if (isHi)
                            "⏰ अंतिम तिथि अनुस्मारक: ${item.titleHi.ifBlank { item.title }}"
                        else
                            "⏰ Application Deadline Alert: ${item.title}"

                        val msg = if (isHi)
                            "आवेदन करने के लिए केवल $days दिन शेष हैं! अंतिम तिथि: ${item.deadlineDate}। तुरंत विवरण देखें।"
                        else
                            "Only $days days left to apply! Deadline: ${item.deadlineDate}. Check details now."

                        viewModelScope.launch {
                            repository.addNotification(
                                AppNotificationEntity(
                                    title = title,
                                    message = msg,
                                    category = "DEADLINE",
                                    targetListingId = item.id,
                                    timestamp = System.currentTimeMillis()
                                )
                            )
                        }

                        NotificationHelper.sendNotification(
                            context = context,
                            title = title,
                            message = msg,
                            notificationId = (item.id.hashCode() and 0x7FFFFFFF),
                            targetListingId = item.id,
                            isDeadlineUrgent = true
                        )
                        sp.edit { putBoolean(alertKey, true) }
                    }
                }
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }

    fun showToastMessage(message: String) {
        _toastMessage.value = message
    }

    fun setDeveloperModeEnabled(enabled: Boolean) {
        devModePrefs.edit {
            putBoolean("developer_mode_enabled", enabled)
        }
        _isDeveloperModeEnabled.value = enabled
        val isHi = _userProfile.value.preferredLanguage == "HI"
        _toastMessage.value = if (enabled) {
            if (isHi) "🛠️ डेवलपर मोड अनलॉक हो गया है।" else "🛠️ Developer Mode unlocked."
        } else {
            if (isHi) "🔒 डेवलपर मोड छिपा दिया गया है।" else "🔒 Developer Mode hidden."
        }
        if (enabled) {
            refreshAppCheckDiagnostics()
        }
    }

    fun refreshAppCheckDiagnostics() {
        val current = _appCheckDiagnostics.value
        val updated = com.example.util.getAppCheckDiagnostics(getApplication())
        _appCheckDiagnostics.value = updated.copy(
            attestationSucceeded = current.attestationSucceeded,
            attestationStatus = current.attestationStatus,
            isTestingToken = false
        )
    }

    fun runLiveAppCheckVerification() {
        val isHi = _userProfile.value.preferredLanguage == "HI"
        _appCheckDiagnostics.value = _appCheckDiagnostics.value.copy(
            isTestingToken = true,
            attestationStatus = null
        )
        com.example.util.testLiveAppCheckToken(getApplication()) { success, message ->
            val fresh = com.example.util.getAppCheckDiagnostics(getApplication())
            val localizedStatus = if (success) {
                if (isHi) "✅ Firebase App Check टोकन सफलतापूर्वक सत्यापित हुआ।" else "✅ $message"
            } else {
                if (isHi) "⚠️ सत्यापन विफल: $message" else "⚠️ $message"
            }
            _appCheckDiagnostics.value = fresh.copy(
                isTestingToken = false,
                attestationSucceeded = success,
                attestationStatus = localizedStatus
            )
        }
    }
}
