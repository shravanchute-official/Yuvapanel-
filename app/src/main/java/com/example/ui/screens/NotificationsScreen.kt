package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.AppNotificationEntity
import com.example.ui.LabhXViewModel
import com.example.ui.theme.LabhAmber
import com.example.ui.theme.LabhBluePrimary
import com.example.ui.theme.LabhRoseUrgent
import com.example.ui.theme.YuvapanelEmeraldSuccess
import com.example.util.EducationEligibilityHelper
import com.example.util.PushDiagnosticsState
import com.example.util.YuvapanelFirebaseMessagingService
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: LabhXViewModel,
    onBackClick: () -> Unit,
    onNotificationClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifications by viewModel.notifications.collectAsState()
    val notificationPrefs by viewModel.notificationPrefs.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val pushDiagnostics by viewModel.pushDiagnostics.collectAsState()
    val isHindi = userProfile.preferredLanguage == "HI"

    var currentTab by remember { mutableIntStateOf(0) } // 0: Inbox, 1: Settings

    LaunchedEffect(Unit) {
        viewModel.refreshPushDiagnostics(userInitiated = false)
    }

    // Permission request launcher for Android 13+
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        viewModel.refreshPushDiagnostics(userInitiated = false)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isHindi) "सूचनाएं एवं रिमाइंडर" else "Alerts & Reminders",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Android 13+ Permission Banner if not granted
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    color = LabhAmber.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.NotificationsOff, contentDescription = null, tint = LabhAmber)
                            Text(
                                text = if (isHindi) "समय पर अलर्ट पाने के लिए नोटिफिकेशन अनुमति दें" else "Enable notification permission to get deadline alerts",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(text = if (isHindi) "अनुमति दें" else "Allow", fontSize = 11.sp)
                        }
                    }
                }
            }

            // Tab bar: Inbox vs Settings
            SecondaryTabRow(
                selectedTabIndex = currentTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(imageVector = Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(text = if (isHindi) "इनबॉक्स (${notifications.size})" else "Inbox (${notifications.size})", fontSize = 13.sp)
                        }
                    },
                    modifier = Modifier.testTag("tab_notif_inbox")
                )
                Tab(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(imageVector = Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(text = if (isHindi) "सेटिंग्स (Settings)" else "Settings", fontSize = 13.sp)
                        }
                    },
                    modifier = Modifier.testTag("tab_notif_settings")
                )
            }

            if (currentTab == 0) {
                // Notifications Inbox
                if (notifications.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(imageVector = Icons.Default.NotificationsNone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(54.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = if (isHindi) "कोई नई सूचना नहीं है" else "No alerts right now", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(notifications) { item ->
                            NotificationItemCard(
                                notification = item,
                                onClick = {
                                    viewModel.markNotificationRead(item.id)
                                    item.targetListingId?.let { listingId ->
                                        onNotificationClick(listingId)
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // Notification Settings (Section 6.4)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Master Toggle
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "मास्टर नोटिफिकेशन (Master Toggle)" else "Master Notifications",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = if (isHindi) "सभी प्रकार के अलर्ट चालू या बंद करें" else "Turn all notifications on or off",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(masterEnabled = it))
                                },
                                modifier = Modifier.testTag("switch_master_notification")
                            )
                        }
                    }

                    // Category-wise Toggles
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isHindi) "श्रेणी अनुसार नोटिफिकेशन" else "Category Controls",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            PrefToggleRow(
                                title = if (isHindi) "सरकारी योजनाएं (Schemes)" else "Government Schemes",
                                checked = notificationPrefs.schemesEnabled && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(schemesEnabled = it))
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            PrefToggleRow(
                                title = if (isHindi) "प्रतियोगी परीक्षाएं (Exams)" else "Competitive Exams",
                                checked = notificationPrefs.examsEnabled && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(examsEnabled = it))
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            PrefToggleRow(
                                title = if (isHindi) "छात्रवृत्तियां (Scholarships)" else "Scholarships",
                                checked = notificationPrefs.scholarshipsEnabled && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(scholarshipsEnabled = it))
                                }
                            )
                        }
                    }

                    // Saved Items Only Toggle (Section 6.4)
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            PrefToggleRow(
                                title = if (isHindi) "केवल सहेजे गए (Saved) अवसरों का रिमाइंडर" else "Only Saved Items Reminders",
                                subtitle = if (isHindi) "केवल उन योजनाओं व परीक्षाओं का अलर्ट पाएं जिन्हें आपने बुकमार्क किया है" else "Only receive alerts for listings in your bookmarks",
                                checked = notificationPrefs.onlySavedReminders && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(onlySavedReminders = it))
                                }
                            )
                        }
                    }

                    // Deadline Intervals (Section 6.4: 7 days, 3 days, 1 day)
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isHindi) "अंतिम तिथि रिमाइंडर अंतराल" else "Deadline Reminder Schedule",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            PrefToggleRow(
                                title = if (isHindi) "7 दिन पहले रिमाइंडर" else "7 Days Before Deadline",
                                checked = notificationPrefs.reminder7Days && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(reminder7Days = it))
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            PrefToggleRow(
                                title = if (isHindi) "3 दिन पहले रिमाइंडर" else "3 Days Before Deadline",
                                checked = notificationPrefs.reminder3Days && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(reminder3Days = it))
                                }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            PrefToggleRow(
                                title = if (isHindi) "1 दिन पहले तत्काल रिमाइंडर" else "1 Day Before Final Deadline",
                                checked = notificationPrefs.reminder1Day && notificationPrefs.masterEnabled,
                                enabled = notificationPrefs.masterEnabled,
                                onCheckedChange = {
                                    viewModel.updateNotificationPrefs(notificationPrefs.copy(reminder1Day = it))
                                }
                            )
                        }
                    }

                    // 0. FCM Token & Push Diagnostics Card
                    PushDiagnosticsCard(
                        diagnostics = pushDiagnostics,
                        hasPermission = hasNotificationPermission,
                        isHindi = isHindi,
                        onRequestPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onCopyToken = { token ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Yuvapanel FCM Token", token))
                            Toast.makeText(
                                context,
                                if (isHindi) "FCM टोकन क्लिपबोर्ड पर कॉपी हो गया!" else "FCM token copied to clipboard!",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onRefreshDiagnostics = {
                            viewModel.refreshPushDiagnostics(userInitiated = true)
                        }
                    )

                    // 1. FCM Cloud Topics & Interests Status Card
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isHindi) "FCM क्लाउड पुश विषय व रुचियां" else "FCM Push Interest Topics",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Text(
                                text = if (isHindi)
                                    "आपकी प्राथमिकताओं और प्रोफ़ाइल के अनुसार ऐप इन FCM विषयों की सदस्यता स्वचालित प्रबंधित करता है:"
                                else
                                    "Based on your profile and preferences, the app automatically synchronizes these FCM topics:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )

                            val stateTopic = YuvapanelFirebaseMessagingService.getStateTopic(userProfile.selectedState)
                            val eduTopic = YuvapanelFirebaseMessagingService.getEducationTopic(userProfile.selectedEducationLevel)

                            FcmTopicBadgeRow(
                                topicName = YuvapanelFirebaseMessagingService.TOPIC_ALL_STUDENTS,
                                label = if (isHindi) "सामान्य छात्र अलर्ट (All Students)" else "All Students Broadcast",
                                isSubscribed = notificationPrefs.masterEnabled,
                                isHindi = isHindi
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            FcmTopicBadgeRow(
                                topicName = YuvapanelFirebaseMessagingService.TOPIC_INTEREST_SCHEMES,
                                label = if (isHindi) "सरकारी योजनाएं (Schemes)" else "Government Schemes",
                                isSubscribed = notificationPrefs.masterEnabled && notificationPrefs.schemesEnabled,
                                isHindi = isHindi
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            FcmTopicBadgeRow(
                                topicName = YuvapanelFirebaseMessagingService.TOPIC_INTEREST_EXAMS,
                                label = if (isHindi) "प्रतियोगी परीक्षाएं (Exams)" else "Competitive Exams",
                                isSubscribed = notificationPrefs.masterEnabled && notificationPrefs.examsEnabled,
                                isHindi = isHindi
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            FcmTopicBadgeRow(
                                topicName = YuvapanelFirebaseMessagingService.TOPIC_INTEREST_SCHOLARSHIPS,
                                label = if (isHindi) "छात्रवृत्तियां (Scholarships)" else "Scholarships & Grants",
                                isSubscribed = notificationPrefs.masterEnabled && notificationPrefs.scholarshipsEnabled,
                                isHindi = isHindi
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            FcmTopicBadgeRow(
                                topicName = stateTopic,
                                label = if (isHindi) "राज्य रुचि (${userProfile.selectedState})" else "State Interest (${userProfile.selectedState})",
                                isSubscribed = notificationPrefs.masterEnabled,
                                isHindi = isHindi
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            val userTier = EducationEligibilityHelper.getEducationTier(userProfile.selectedEducationLevel)
                            val eligibleTiers = EducationEligibilityHelper.getEligibleTiersDescription(userProfile.selectedEducationLevel, isHindi)

                            FcmTopicBadgeRow(
                                topicName = eduTopic,
                                label = if (isHindi) "योग्यता पदानुक्रम (Tier $userTier: ${userProfile.selectedEducationLevel})" else "Education Tier $userTier: ${userProfile.selectedEducationLevel}",
                                isSubscribed = notificationPrefs.masterEnabled,
                                isHindi = isHindi
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isHindi)
                                            "पदानुक्रम सक्रिय: Tier $userTier होने के कारण आपको $eligibleTiers स्तर के सभी अवसर स्वतः डिलीवर होंगे (कोई अवसर नहीं छूटेगा)।"
                                        else
                                            "Tier matching active: As Tier $userTier, you automatically receive alerts for $eligibleTiers opportunities.",
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                            FcmTopicBadgeRow(
                                topicName = YuvapanelFirebaseMessagingService.TOPIC_DEADLINE_ALERTS,
                                label = if (isHindi) "अंतिम तिथि अनुस्मारक (Deadlines)" else "Urgent Deadlines",
                                isSubscribed = notificationPrefs.masterEnabled,
                                isHindi = isHindi
                            )
                        }
                    }

                    // 2. Interest-Matching Push Trigger Testing Panel (Debug builds only)
                    if (com.example.BuildConfig.DEBUG) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = LabhAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isHindi) "रुचि-आधारित पुश टेस्ट ट्रिगर्स" else "Test Interest-Matching Triggers",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Text(
                                    text = if (isHindi)
                                        "विभिन्न श्रेणियों के लिए पुश ट्रिगर का परीक्षण करें। यदि श्रेणी सेटिंग्स में बंद है तो रुचि फ़िल्टर उसे रोक देगा:"
                                    else
                                        "Trigger real push alerts for different categories. If an interest category is disabled, the filter will suppress it:",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 15.sp
                                )

                                // 1. Schemes Trigger Button
                                Button(
                                    onClick = { viewModel.triggerInterestNotification("SCHEME") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("trigger_scheme_push_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHindi) "📢 योजना अपडेट ट्रिगर (Scheme Alert)" else "📢 Trigger Scheme Alert",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                // 2. Exams Trigger Button
                                Button(
                                    onClick = { viewModel.triggerInterestNotification("EXAM") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("trigger_exam_push_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = LabhAmber),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHindi) "🎯 परीक्षा अलर्ट ट्रिगर (Exam Alert)" else "🎯 Trigger Exam Alert",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }

                                // 3. Scholarship Trigger Button
                                Button(
                                    onClick = { viewModel.triggerInterestNotification("SCHOLARSHIP") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("trigger_scholarship_push_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = YuvapanelEmeraldSuccess),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHindi) "🎓 छात्रवृत्ति अलर्ट ट्रिगर (Scholarship Alert)" else "🎓 Trigger Scholarship Alert",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }

                                // 4. Urgent Deadline Trigger Button
                                Button(
                                    onClick = { viewModel.triggerInterestNotification("DEADLINE") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("trigger_deadline_push_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = LabhRoseUrgent),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHindi) "⏰ अंतिम तिथि अनुस्मारक ट्रिगर (Deadline Alert)" else "⏰ Trigger Deadline Reminder",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (isHindi) "ℹ️ FCM पुश नोटिफिकेशन्स आपके डिवाइस के नोटिफिकेशन ट्रे में सीधे प्रदर्शित होते हैं।" else "ℹ️ FCM push alerts are delivered directly to your device notification tray.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun NotificationItemCard(
    notification: AppNotificationEntity,
    onClick: () -> Unit
) {
    val timeFormatted = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        .format(Date(notification.timestamp))

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!notification.isRead) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = if (!notification.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = if (!notification.isRead) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        fontWeight = if (!notification.isRead) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(LabhRoseUrgent, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = notification.message,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = timeFormatted,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
fun PrefToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            subtitle?.let {
                Text(
                    text = it,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
fun FcmTopicBadgeRow(
    topicName: String,
    label: String,
    isSubscribed: Boolean,
    isHindi: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Topic: $topicName",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isSubscribed) YuvapanelEmeraldSuccess.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
            border = BorderStroke(
                1.dp,
                if (isSubscribed) YuvapanelEmeraldSuccess.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isSubscribed) Icons.Default.Check else Icons.Default.Close,
                    contentDescription = null,
                    tint = if (isSubscribed) YuvapanelEmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = if (isSubscribed) {
                        if (isHindi) "सक्रिय" else "Subscribed"
                    } else {
                        if (isHindi) "निष्क्रिय" else "Inactive"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSubscribed) YuvapanelEmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PushDiagnosticsCard(
    diagnostics: PushDiagnosticsState,
    hasPermission: Boolean,
    isHindi: Boolean,
    onRequestPermission: () -> Unit,
    onCopyToken: (String) -> Unit,
    onRefreshDiagnostics: () -> Unit
) {
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(2000)
            justCopied = false
        }
    }

    val permissionGranted = hasPermission && diagnostics.hasNotificationPermission
    val isReady = permissionGranted && !diagnostics.fcmToken.isNullOrBlank() && diagnostics.isTokenSyncedToCloud
    val syncTimeFormatted = remember(diagnostics.lastTokenSyncAtMillis) {
        if (diagnostics.lastTokenSyncAtMillis > 0L) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(diagnostics.lastTokenSyncAtMillis))
        } else null
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isReady) YuvapanelEmeraldSuccess.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("push_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header & Readiness Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = if (isReady) YuvapanelEmeraldSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isHindi) "FCM टोकन और पुश डायग्नोस्टिक्स" else "FCM Token & Push Diagnostics",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isReady) YuvapanelEmeraldSuccess.copy(alpha = 0.14f) else LabhAmber.copy(alpha = 0.16f),
                    border = BorderStroke(
                        1.dp,
                        if (isReady) YuvapanelEmeraldSuccess.copy(alpha = 0.4f) else LabhAmber.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (isReady) {
                            if (isHindi) "सक्रिय (Ready)" else "Ready"
                        } else {
                            if (isHindi) "जांच / सिंक लंबित" else "Sync Pending"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isReady) YuvapanelEmeraldSuccess else LabhAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // 1. OS Notification Permission Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (permissionGranted) Icons.Default.CheckCircle else Icons.Default.NotificationsOff,
                        contentDescription = null,
                        tint = if (permissionGranted) YuvapanelEmeraldSuccess else LabhAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = if (isHindi) "डिवाइस नोटिफिकेशन अनुमति" else "Notification Permission",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (permissionGranted) {
                                if (isHindi) "अनुमति स्वीकृत (Granted)" else "Granted for system tray alerts"
                            } else {
                                if (isHindi) "अनुमति बंद है — अलर्ट के लिए चालू करें" else "Denied — allow permission for push alerts"
                            },
                            fontSize = 11.sp,
                            color = if (permissionGranted) YuvapanelEmeraldSuccess else LabhAmber
                        )
                    }
                }

                if (!permissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("diag_allow_permission_button")
                    ) {
                        Text(
                            text = if (isHindi) "अनुमति दें" else "Allow",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

            // 2. Masked FCM Token Box + Copy Button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "डिवाइस FCM रजिस्ट्रेशन टोकन" else "Device FCM Registration Token",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = diagnostics.maskedToken.ifBlank {
                                if (isHindi) "टोकन प्रतीक्षा में (Play Services)..." else "Waiting for Play Services token..."
                            },
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("diag_fcm_token_text")
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = {
                            diagnostics.fcmToken?.let { token ->
                                onCopyToken(token)
                                justCopied = true
                            }
                        },
                        enabled = !diagnostics.fcmToken.isNullOrBlank(),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("diag_copy_token_button")
                    ) {
                        Icon(
                            imageVector = if (justCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = if (isHindi) "FCM टोकन कॉपी करें" else "Copy FCM token",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (justCopied) {
                                if (isHindi) "कॉपी हुआ" else "Copied"
                            } else {
                                if (isHindi) "कॉपी करें" else "Copy Token"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. Cloud Token Sync & Background Worker Status
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (diagnostics.isTokenSyncedToCloud) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = if (diagnostics.isTokenSyncedToCloud) YuvapanelEmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = when {
                            diagnostics.isTokenSyncedToCloud && syncTimeFormatted != null ->
                                if (isHindi) "क्लाउड फ़ायरस्टोर टोकन सिंक: सक्रिय ($syncTimeFormatted)"
                                else "Cloud Firestore token registered ($syncTimeFormatted)"
                            diagnostics.isTokenSyncedToCloud ->
                                if (isHindi) "क्लाउड फ़ायरस्टोर टोकन सिंक: सक्रिय"
                                else "Cloud Firestore token registered"
                            else ->
                                if (isHindi) "क्लाउड टोकन सिंक: लंबित (इंटरनेट पर स्वतः सिंक)"
                                else "Cloud token registration pending"
                        },
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isHindi)
                            "बैकग्राउंड ऑटो-सिंक (15 मिनट) सक्रिय • ${diagnostics.activeTopicCount} FCM विषय सक्रिय"
                        else
                            "Background 15-min auto-sync active • ${diagnostics.activeTopicCount} active FCM topics",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!diagnostics.lastPushError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LabhRoseUrgent.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = LabhRoseUrgent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = diagnostics.lastPushError,
                            fontSize = 10.5.sp,
                            color = LabhRoseUrgent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 4. Refresh & Re-Sync Action Button
            OutlinedButton(
                onClick = onRefreshDiagnostics,
                enabled = !diagnostics.isRefreshing,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("diag_refresh_push_button")
            ) {
                if (diagnostics.isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "टोकन और विषय सिंक हो रहे हैं..." else "Refreshing token & topics...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = if (isHindi) "पुश टोकन रीफ़्रेश करें" else "Refresh push token and topics",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "टोकन और विषय रीफ़्रेश करें (Re-Sync)" else "Refresh Token & Re-Sync Topics",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
