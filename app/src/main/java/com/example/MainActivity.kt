package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ListingEntity
import com.example.ui.LabhXViewModel
import com.example.ui.components.PasswordPromptDialog
import com.example.ui.components.UnsaveConfirmationDialog
import com.example.ui.screens.AdminCmsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DataSourcesScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.DeveloperAppCheckGuideScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.theme.LabhBlueActive
import com.example.ui.theme.LabhRoseUrgent
import com.example.ui.theme.YuvapanelTheme
import com.example.util.configureAppCheck
import com.example.util.NotificationHelper
import com.example.ui.util.Strings

class MainActivity : ComponentActivity() {
    private val viewModel: LabhXViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check before any Firebase operations or UI rendering
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        // Initialize Android notification channels
        NotificationHelper.createNotificationChannels(this)

        // Check if app was opened via FCM push notification with a target listing
        extractTargetListingId(intent)?.let { targetId ->
            viewModel.navigateToDetail(targetId)
        }

        // Initialize Google Mobile Ads (AdMob) asynchronously on IO dispatcher
        // Skip on emulators to prevent Mesa GPU rendernode errors and AdServices measurement binding failures
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                if (com.example.ui.components.AdMobManager.isEmulator()) {
                    android.util.Log.i("MainActivity", "Emulator environment detected: skipping AdMob init to prevent Mesa & AdServices driver errors")
                    return@launch
                }

                if (BuildConfig.DEBUG) {
                    val requestConfiguration = com.google.android.gms.ads.RequestConfiguration.Builder()
                        .setTestDeviceIds(listOf(com.google.android.gms.ads.AdRequest.DEVICE_ID_EMULATOR))
                        .build()
                    com.google.android.gms.ads.MobileAds.setRequestConfiguration(requestConfiguration)
                }

                com.google.android.gms.ads.MobileAds.initialize(this@MainActivity) {
                    runOnUiThread {
                        com.example.ui.components.AdMobManager.loadInterstitial(this@MainActivity)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "AdMob initialization notice: ${e.message}")
            }
        }

        setContent {
            YuvapanelTheme {
                YuvapanelApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        extractTargetListingId(intent)?.let { targetId ->
            viewModel.navigateToDetail(targetId)
        }
    }

    private fun extractTargetListingId(intent: Intent?): String? {
        return intent?.getStringExtra("target_listing_id")?.takeIf { it.isNotBlank() }
            ?: intent?.getStringExtra("listing_id")?.takeIf { it.isNotBlank() }
    }
}

@Composable
fun YuvapanelApp(viewModel: LabhXViewModel) {
    val userProfile by viewModel.userProfile.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val showInterstitial by viewModel.showInterstitial.collectAsState()
    val allListings by viewModel.allListings.collectAsState()
    val unsaveConfirmItem by viewModel.unsaveConfirmItem.collectAsState()

    val isHindi = userProfile.preferredLanguage == "HI"
    val unreadNotifsCount = notifications.count { !it.isRead }

    val snackbarHostState = remember { SnackbarHostState() }

    // Navigation state
    val navTargetId by viewModel.targetListingDetailId.collectAsState()
    var selectedListingId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(navTargetId) {
        navTargetId?.let { targetId ->
            selectedListingId = targetId
            viewModel.navigateToDetail(null)
        }
    }

    val selectedListing = remember(selectedListingId, allListings) {
        selectedListingId?.let { id -> allListings.find { it.id == id } }
    }
    var showAdminCms by remember { mutableStateOf(false) }
    var showNotificationsScreen by remember { mutableStateOf(false) }
    var showAuthScreen by remember { mutableStateOf(false) }
    var showDataSourcesScreen by remember { mutableStateOf(false) }
    var showPrivacyPolicyScreen by remember { mutableStateOf(false) }
    var showDeveloperAppCheckGuide by remember { mutableStateOf(false) }
    var currentBottomTab by remember { mutableIntStateOf(0) } // 0: Home, 1: Saved, 2: Alerts, 3: Profile

    // Network & Offline Status
    val networkStatus by viewModel.networkStatus.collectAsState()
    val isRetryingNetwork by viewModel.isRetryingNetwork.collectAsState()
    val dismissedOfflineWarning by viewModel.dismissedOfflineWarning.collectAsState()
    var showNoInternetFullScreen by remember { mutableStateOf(false) }

    // Hardware/gesture Back handling: return to Home tab if on another bottom tab
    BackHandler(enabled = currentBottomTab != 0 && selectedListingId == null && !showAdminCms && !showNotificationsScreen && !showAuthScreen && !showDataSourcesScreen && !showPrivacyPolicyScreen && !showDeveloperAppCheckGuide && !showNoInternetFullScreen) {
        currentBottomTab = 0
    }

    // Lock Feature specifically for Admin CMS (Data Sources is 100% public for all users)
    var pendingLockedTarget by remember { mutableStateOf<String?>(null) } // "ADMIN_CMS"
    val promptUnlockAdminCms = {
        pendingLockedTarget = "ADMIN_CMS"
    }

    // Listen for toast messages
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val currentContext = androidx.compose.ui.platform.LocalContext.current
    val currentActivity = currentContext as? android.app.Activity

    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled */ }

    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    currentContext,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Interstitial Ad (configured via BuildConfig / Secrets; frequency-capped and shown only when loaded)
    if (showInterstitial) {
        LaunchedEffect(showInterstitial) {
            if (currentActivity != null && com.example.ui.components.AdMobManager.isInterstitialLoaded()) {
                com.example.ui.components.AdMobManager.showInterstitial(
                    activity = currentActivity,
                    onShown = { viewModel.markInterstitialShown() },
                    onDismissed = { viewModel.dismissInterstitial() }
                )
            } else {
                viewModel.dismissInterstitial()
                currentActivity?.let { com.example.ui.components.AdMobManager.loadInterstitial(it) }
            }
        }
    }

    // Password Lock Dialog strictly for Admin CMS (PIN verified via one-way SHA-256 hash)
    if (pendingLockedTarget != null) {
        PasswordPromptDialog(
            targetName = if (isHindi) "एडमिन सीएमएस (CMS Panel)" else "Admin CMS Panel",
            isHindi = isHindi,
            onDismiss = {
                pendingLockedTarget = null
            },
            onSuccess = {
                pendingLockedTarget = null
                showAdminCms = true
            }
        )
    }

    // Privacy Policy screen overlay (accessible from AuthScreen, Profile, and elsewhere)
    if (showPrivacyPolicyScreen) {
        BackHandler {
            showPrivacyPolicyScreen = false
        }
        PrivacyPolicyScreen(
            isHindi = isHindi,
            onBackClick = { showPrivacyPolicyScreen = false }
        )
        return
    }

    // Phone Number Auth step on first launch (User requirement)
    if (!userProfile.isAuthenticated && !userProfile.isAuthSkipped && !userProfile.isOnboarded) {
        AuthScreen(
            viewModel = viewModel,
            isHindi = isHindi,
            onAuthSuccess = {
                // Proceeds to onboarding
            },
            onSkip = {
                viewModel.skipAuth()
            },
            onNavigatePrivacyPolicy = {
                showPrivacyPolicyScreen = true
            }
        )
        return
    }

    // Onboarding flow
    if (!userProfile.isOnboarded) {
        OnboardingScreen(
            isHindi = isHindi,
            onFinish = { state, edu, cat, gender ->
                viewModel.completeOnboarding(state, edu, cat, gender)
            },
            onSkip = {
                viewModel.skipOnboarding()
            }
        )
        return
    }

    // Full Screen Overlays: Detail Screen, Admin Screen, Data Sources, Auth
    if (showAuthScreen) {
        BackHandler {
            showAuthScreen = false
        }
        AuthScreen(
            viewModel = viewModel,
            isHindi = isHindi,
            onAuthSuccess = { showAuthScreen = false },
            onSkip = { showAuthScreen = false },
            onNavigatePrivacyPolicy = {
                showPrivacyPolicyScreen = true
            }
        )
        return
    }

    if (showDataSourcesScreen) {
        BackHandler {
            showDataSourcesScreen = false
        }
        DataSourcesScreen(
            isHindi = isHindi,
            onBackClick = { showDataSourcesScreen = false }
        )
        return
    }

    // Global Unsave Confirmation Dialog (works on Home, Saved, and Detail screen)
    unsaveConfirmItem?.let { item ->
        UnsaveConfirmationDialog(
            listing = item,
            isHindi = isHindi,
            onConfirm = { viewModel.confirmUnsave(item) },
            onDismiss = { viewModel.cancelUnsave() }
        )
    }

    // No Internet Full-Screen View (Renders offline bundled illustration img_no_internet)
    val shouldShowNoInternetOverlay = showNoInternetFullScreen ||
        (networkStatus == com.example.util.NetworkStatus.UNAVAILABLE && !dismissedOfflineWarning)

    if (shouldShowNoInternetOverlay) {
        BackHandler {
            showNoInternetFullScreen = false
            viewModel.dismissOfflineWarning()
        }
        com.example.ui.components.NoInternetView(
            isHindi = isHindi,
            isSlowConnection = networkStatus == com.example.util.NetworkStatus.SLOW,
            isRetrying = isRetryingNetwork,
            onRetry = { viewModel.retryNetworkConnection() },
            onViewSavedOffline = {
                showNoInternetFullScreen = false
                viewModel.dismissOfflineWarning()
                currentBottomTab = 1
            },
            onDismissOrContinueOffline = {
                showNoInternetFullScreen = false
                viewModel.dismissOfflineWarning()
            }
        )
        return
    }

    // Full Screen Overlays: Detail Screen or Admin Screen
    if (selectedListing != null) {
        BackHandler {
            viewModel.triggerInterstitialAd()
            selectedListingId = null
        }
        DetailScreen(
            listing = selectedListing,
            isHindi = isHindi,
            onBackClick = {
                viewModel.triggerInterstitialAd()
                selectedListingId = null
            },
            onBookmarkToggle = {
                viewModel.toggleBookmark(selectedListing)
            }
        )
        return
    }

    if (showAdminCms) {
        BackHandler {
            showAdminCms = false
        }
        AdminCmsScreen(
            viewModel = viewModel,
            onBackClick = { showAdminCms = false }
        )
        return
    }

    if (showNotificationsScreen) {
        BackHandler {
            showNotificationsScreen = false
        }
        NotificationsScreen(
            viewModel = viewModel,
            onBackClick = { showNotificationsScreen = false },
            onNotificationClick = { listingId ->
                showNotificationsScreen = false
                selectedListingId = listingId
            }
        )
        return
    }

    if (showDeveloperAppCheckGuide) {
        BackHandler {
            showDeveloperAppCheckGuide = false
        }
        DeveloperAppCheckGuideScreen(
            viewModel = viewModel,
            isHindi = isHindi,
            onBackClick = { showDeveloperAppCheckGuide = false }
        )
        return
    }

    // Main App Shell with Bottom Navigation
    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = LabhBlueActive,
        selectedTextColor = LabhBlueActive,
        indicatorColor = Color(0xFFEFF6FF),
        unselectedIconColor = Color(0xFF64748B),
        unselectedTextColor = Color(0xFF64748B)
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.testTag("main_bottom_navigation")
            ) {
                // Tab 0: Home
                NavigationBarItem(
                    selected = currentBottomTab == 0,
                    onClick = { currentBottomTab = 0 },
                    icon = {
                        Icon(
                            imageVector = if (currentBottomTab == 0) Icons.Filled.Home else Icons.Outlined.Home,
                            contentDescription = "Home"
                        )
                    },
                    label = {
                        Text(
                            text = if (isHindi) "होम" else "Home",
                            fontSize = 11.sp,
                            fontWeight = if (currentBottomTab == 0) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_item_home")
                )

                // Tab 1: Saved (Bookmarks)
                NavigationBarItem(
                    selected = currentBottomTab == 1,
                    onClick = { currentBottomTab = 1 },
                    icon = {
                        Icon(
                            imageVector = if (currentBottomTab == 1) Icons.Filled.Bookmarks else Icons.Outlined.Bookmarks,
                            contentDescription = "Saved"
                        )
                    },
                    label = {
                        Text(
                            text = Strings.get("saved", isHindi),
                            fontSize = 11.sp,
                            fontWeight = if (currentBottomTab == 1) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_item_saved")
                )

                // Tab 2: Alerts & Notifications
                NavigationBarItem(
                    selected = currentBottomTab == 2,
                    onClick = { currentBottomTab = 2 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (unreadNotifsCount > 0) {
                                    Badge(containerColor = LabhRoseUrgent) {
                                        Text(unreadNotifsCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (currentBottomTab == 2) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                contentDescription = "Alerts"
                            )
                        }
                    },
                    label = {
                        Text(
                            text = Strings.get("notifications", isHindi),
                            fontSize = 11.sp,
                            fontWeight = if (currentBottomTab == 2) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_item_alerts")
                )

                // Tab 3: Profile
                NavigationBarItem(
                    selected = currentBottomTab == 3,
                    onClick = { currentBottomTab = 3 },
                    icon = {
                        Icon(
                            imageVector = if (currentBottomTab == 3) Icons.Filled.Person else Icons.Outlined.Person,
                            contentDescription = "Profile"
                        )
                    },
                    label = {
                        Text(
                            text = Strings.get("profile", isHindi),
                            fontSize = 11.sp,
                            fontWeight = if (currentBottomTab == 3) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = navItemColors,
                    modifier = Modifier.testTag("nav_item_profile")
                )
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            com.example.ui.components.OfflineStatusBar(
                networkStatus = networkStatus,
                isHindi = isHindi,
                onRetryClick = { viewModel.retryNetworkConnection() },
                onOpenFullView = { showNoInternetFullScreen = true }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Crossfade(targetState = currentBottomTab, label = "tab_crossfade") { tab ->
                    when (tab) {
                        0 -> HomeScreen(
                            viewModel = viewModel,
                            onListingClick = { listing ->
                                selectedListingId = listing.id
                            },
                            onNavigateDataSources = {
                                showDataSourcesScreen = true
                            }
                        )
                        1 -> SavedScreen(
                            viewModel = viewModel,
                            onListingClick = { listing ->
                                selectedListingId = listing.id
                            }
                        )
                        2 -> NotificationsScreen(
                            viewModel = viewModel,
                            onBackClick = { currentBottomTab = 0 },
                            onNotificationClick = { listingId ->
                                selectedListingId = listingId
                            }
                        )
                        3 -> ProfileScreen(
                            viewModel = viewModel,
                            onNavigateNotifications = {
                                showNotificationsScreen = true
                            },
                            onNavigateAdmin = {
                                promptUnlockAdminCms()
                            },
                            onNavigateAuth = {
                                showAuthScreen = true
                            },
                            onNavigateDataSources = {
                                showDataSourcesScreen = true
                            },
                            onNavigatePrivacyPolicy = {
                                showPrivacyPolicyScreen = true
                            },
                            onNavigateDeveloperGuide = {
                                viewModel.refreshAppCheckDiagnostics()
                                showDeveloperAppCheckGuide = true
                            }
                        )
                    }
                }
            }
        }
    }
}
