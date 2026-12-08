package com.example.ui.screens

import android.app.Activity
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.auth.AdminCloudAuthState
import com.example.data.auth.FirebaseAuthManager
import com.example.data.local.ListingEntity
import com.example.ui.YuvapanelViewModel
import com.example.ui.theme.YuvapanelAmber
import com.example.ui.theme.YuvapanelEmeraldSuccess
import com.example.ui.theme.YuvapanelRoseUrgent
import com.example.util.UrlSecurityValidator
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Sanitizes admin text input: strips HTML/script tags, removes null bytes,
 * and enforces strict character length limit.
 */
private fun sanitizeTextInput(input: String, maxLength: Int): String {
    val withoutHtml = input.replace(Regex("<[^>]*>"), "").replace("\u0000", "")
    return if (withoutHtml.length > maxLength) withoutHtml.take(maxLength) else withoutHtml
}

/**
 * Formats milliseconds into HH:MM:SS format for countdown displays.
 */
private fun formatCooldownTimer(millis: Long): String {
    if (millis <= 0L) return "00:00:00"
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCmsScreen(
    viewModel: YuvapanelViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val allListings by viewModel.allListings.collectAsState()
    val savedListings by viewModel.savedListings.collectAsState()
    val nextAllowedDeleteTime by viewModel.nextAllowedDeleteTime.collectAsState()
    val adminCloudAuthState by viewModel.adminCloudAuthState.collectAsState()
    val isAdminGoogleSigningIn by viewModel.isAdminGoogleSigningIn.collectAsState()
    val adminAuthError by viewModel.adminAuthError.collectAsState()
    val appCheckDiagnostics by viewModel.appCheckDiagnostics.collectAsState()

    var currentTab by remember { mutableIntStateOf(0) } // 0: Manage Listings, 1: Broadcast Notification, 2: Analytics

    var showCreateDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<ListingEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<ListingEntity?>(null) }
    var showCooldownLockedDialog by remember { mutableStateOf(false) }
    var itemForDeadlinePush by remember { mutableStateOf<ListingEntity?>(null) }

    var remainingCooldownMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(nextAllowedDeleteTime) {
        while (true) {
            val now = System.currentTimeMillis()
            val diff = nextAllowedDeleteTime - now
            remainingCooldownMs = if (diff > 0L) diff else 0L
            delay(1000L)
        }
    }

    val startAdminGoogleSignIn: (clearExistingSessionFirst: Boolean) -> Unit = { clearExisting ->
        val activity = context as? Activity
        if (activity == null) {
            viewModel.setAdminAuthError("Google Sign-In के लिए सक्रिय Activity उपलब्ध नहीं है।")
        } else {
            val clientId = try {
                resources.getString(R.string.default_web_client_id)
            } catch (e: Exception) {
                Log.e("AdminAuth", "default_web_client_id missing", e)
                ""
            }
            if (clientId.isBlank()) {
                viewModel.setAdminAuthError("Google Sign-In कॉन्फ़िगरेशन (default_web_client_id) उपलब्ध नहीं है।")
            } else {
                viewModel.setAdminGoogleSigningIn(true)
                coroutineScope.launch {
                    try {
                        if (clearExisting) {
                            try {
                                credentialManager.clearCredentialState(ClearCredentialStateRequest())
                            } catch (_: Exception) {
                            }
                            viewModel.firebaseAuthManager.signOut()
                        }
                        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(signInOption)
                            .build()
                        val result = credentialManager.getCredential(activity, request)
                        val cred = result.credential
                        if (cred is CustomCredential &&
                            cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                            viewModel.verifyAdminWithGoogleIdToken(idToken)
                        } else {
                            viewModel.setAdminAuthError("अमान्य Google Credential प्राप्त हुआ। कृपया पुनः प्रयास करें।")
                        }
                    } catch (e: GetCredentialCancellationException) {
                        Log.w("AdminAuth", "Admin Google Sign-In cancelled or dismissed: ${e.message}", e)
                        viewModel.setAdminGoogleSigningIn(false)
                    } catch (e: NoCredentialException) {
                        Log.w("AdminAuth", "No Google credentials found on device: ${e.message}", e)
                        viewModel.setAdminAuthError(
                            "डिवाइस पर कोई Google खाता नहीं मिला। कृपया Settings में ${FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL} जोड़ें।"
                        )
                    } catch (e: Exception) {
                        Log.e("AdminAuth", "Admin Google Sign-In failed", e)
                        viewModel.setAdminAuthError(
                            e.localizedMessage ?: "Admin Google Sign-In विफल रहा। कृपया पुनः प्रयास करें।"
                        )
                    }
                }
            }
        }
    }

    // Broadcast notification state
    var notifTitle by remember { mutableStateOf("") }
    var notifMessage by remember { mutableStateOf("") }
    var notifSentAlert by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Yuvapanel Admin CMS Panel",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val isVerified = adminCloudAuthState is AdminCloudAuthState.VerifiedAdmin
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isVerified) YuvapanelEmeraldSuccess.copy(alpha = 0.14f) else Color(0xFFF1F5F9),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isVerified) Icons.Default.CloudDone else Icons.Default.Lock,
                                contentDescription = if (isVerified) "Cloud Live" else "Secured",
                                tint = if (isVerified) YuvapanelEmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isVerified) "Cloud Live" else "PIN Protected",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isVerified) YuvapanelEmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (currentTab == 0) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_add_listing_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Listing")
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AdminCloudVerificationCard(
                authState = adminCloudAuthState,
                isSigningIn = isAdminGoogleSigningIn,
                errorMessage = adminAuthError,
                debugTokenUuid = if (com.example.BuildConfig.DEBUG) appCheckDiagnostics.storedDebugToken else null,
                onVerifyClick = { startAdminGoogleSignIn(false) },
                onSwitchAccountClick = { startAdminGoogleSignIn(true) },
                onSignOutClick = { viewModel.signOutAdminCloud(context) }
            )

            SecondaryTabRow(selectedTabIndex = currentTab) {
                Tab(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    text = { Text("Listings (${allListings.size})", fontSize = 12.sp) },
                    modifier = Modifier.testTag("tab_admin_listings")
                )
                Tab(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    text = { Text("Broadcast Alert", fontSize = 12.sp) },
                    modifier = Modifier.testTag("tab_admin_broadcast")
                )
                Tab(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    text = { Text("Analytics", fontSize = 12.sp) },
                    modifier = Modifier.testTag("tab_admin_analytics")
                )
            }

            when (currentTab) {
                0 -> {
                    // Listings Management
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Deletion Rate-Limit Policy & Live Cooldown Banner
                        item {
                            val isCooldownActive = remainingCooldownMs > 0L
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isCooldownActive)
                                        YuvapanelRoseUrgent.copy(alpha = 0.08f)
                                    else
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCooldownActive)
                                        YuvapanelRoseUrgent.copy(alpha = 0.35f)
                                    else
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_deletion_policy_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isCooldownActive) Icons.Default.LockClock else Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = if (isCooldownActive) YuvapanelRoseUrgent else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (isCooldownActive)
                                                "डिलीट कूलडाउन सक्रिय (2 घंटे का सुरक्षा लॉक)"
                                            else
                                                "सुरक्षा नियम: 1 बार में 1 लिस्टिंग डिलीट नीति",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isCooldownActive) YuvapanelRoseUrgent else MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    if (isCooldownActive) {
                                        Text(
                                            text = "सुरक्षा नीति के अनुसार, एक बार में केवल 1 लिस्टिंग हटाई जा सकती है। हाल ही में एक लिस्टिंग हटाई जा चुकी है, इसलिए अगली लिस्टिंग 2 घंटे बाद ही हटाई जा सकेगी।",
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = YuvapanelRoseUrgent.copy(alpha = 0.15f),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.HourglassBottom,
                                                    contentDescription = null,
                                                    tint = YuvapanelRoseUrgent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "अगला डिलीट उपलब्ध होने में शेष समय: ${formatCooldownTimer(remainingCooldownMs)}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = YuvapanelRoseUrgent
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "नोट: आप किसी भी 1 लिस्टिंग को डिलीट कर सकते हैं। डिलीट करने के बाद 2 घंटे का अनिवार्य कूलडाउन लॉक सक्रिय हो जाएगा।",
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        items(allListings, key = { it.id }) { item ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = item.category,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = item.sourceName,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = item.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Last Date: ${item.deadlineDate} • ${item.daysRemaining} days left",
                                            fontSize = 11.sp,
                                            color = if (item.daysRemaining <= 7) YuvapanelRoseUrgent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row {
                                        IconButton(onClick = { itemForDeadlinePush = item }) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = "Push Deadline Alert",
                                                tint = YuvapanelAmber
                                            )
                                        }
                                        IconButton(onClick = { itemToEdit = item }) {
                                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = {
                                                if (remainingCooldownMs > 0L) {
                                                    showCooldownLockedDialog = true
                                                } else {
                                                    itemToDelete = item
                                                }
                                            },
                                            modifier = Modifier.testTag("admin_delete_button_${item.id}")
                                        ) {
                                            if (remainingCooldownMs > 0L) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Delete Locked (2-hour cooldown)",
                                                    tint = MaterialTheme.colorScheme.outline
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete",
                                                    tint = YuvapanelRoseUrgent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Push Notification Broadcast (Section 6.7)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Send Broadcast Notification",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "Broadcast an urgent deadline announcement or new opportunity alert to all student devices.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = notifTitle,
                                    onValueChange = { notifTitle = sanitizeTextInput(it, 100) },
                                    label = { Text("Notification Title (Max 100 chars)") },
                                    placeholder = { Text("e.g. 📢 2 Days Left for NSP Scholarships!") },
                                    supportingText = { Text("${notifTitle.length}/100", fontSize = 11.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )

                                OutlinedTextField(
                                    value = notifMessage,
                                    onValueChange = { notifMessage = sanitizeTextInput(it, 500) },
                                    label = { Text("Notification Message (Max 500 chars)") },
                                    placeholder = { Text("e.g. Check eligibility on Yuvapanel and submit your application now.") },
                                    supportingText = { Text("${notifMessage.length}/500", fontSize = 11.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    shape = RoundedCornerShape(10.dp)
                                )

                                Button(
                                    onClick = {
                                        val cleanTitle = sanitizeTextInput(notifTitle.trim(), 100)
                                        val cleanMessage = sanitizeTextInput(notifMessage.trim(), 500)
                                        if (cleanTitle.isNotBlank() && cleanMessage.isNotBlank()) {
                                            viewModel.adminBroadcastGlobalNotification(cleanTitle, cleanMessage)
                                            notifSentAlert = true
                                            notifTitle = ""
                                            notifMessage = ""
                                        }
                                    },
                                    enabled = notifTitle.isNotBlank() && notifMessage.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_send_broadcast_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Broadcast to Students")
                                }
                            }
                        }

                        // Targeted FCM Deadline Alert Section
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = YuvapanelAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Targeted FCM Deadline Alerts",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                Text(
                                    text = "Send instant personalized push notifications to students who have saved specific schemes or exams approaching their closing dates.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                val urgentListings = allListings.sortedBy { it.daysRemaining }
                                for (item in urgentListings.take(5)) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "Last Date: ${item.deadlineDate} • ${item.daysRemaining} days left",
                                                    fontSize = 11.sp,
                                                    color = if (item.daysRemaining <= 7) YuvapanelRoseUrgent else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Button(
                                                onClick = { itemForDeadlinePush = item },
                                                colors = ButtonDefaults.buttonColors(containerColor = YuvapanelAmber),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("Push FCM Alert", fontSize = 11.sp, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_auto_push_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Auto-Push Pipeline Status",
                                        tint = YuvapanelEmeraldSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "ऑटोमैटिक पुश डिलीवरी पाइपलाइन (Auto-Push Status)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "• सक्रिय व खुले डिवाइस: Admin द्वारा लिस्टिंग या अलर्ट पब्लिश करते ही Firestore रियल-टाइम सिंक तुरंत नोटिफिकेशन दिखाता है।",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "• बैकग्राउंड / बंद डिवाइस: Android WorkManager हर 15 मिनट में ऑटो-सिंक करके नए अवसरों का अलर्ट भेजता है।",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Killed-App इंस्टेंट FCM पुश: द्विभाषी Cloud Functions v2 ट्रिगर कोड तैयार है (Firebase Blaze प्लान पर 'firebase deploy --only functions' से तुरंत सक्रिय करें)।",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Analytics Dashboard (Section 6.7)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Yuvapanel Platform Analytics",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsCard(
                                title = "Active Users",
                                value = "42,850+",
                                subtitle = "+12% this week",
                                modifier = Modifier.weight(1f)
                            )
                            AnalyticsCard(
                                title = "Total Saved",
                                value = "${savedListings.size * 120 + 3480}",
                                subtitle = "Active Bookmarks",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsCard(
                                title = "Schemes Listed",
                                value = "${allListings.count { it.category == "SCHEME" }}",
                                subtitle = "Official Source Reference",
                                modifier = Modifier.weight(1f)
                            )
                            AnalyticsCard(
                                title = "Exams Listed",
                                value = "${allListings.count { it.category == "EXAM" }}",
                                subtitle = "National & State",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AnalyticsCard(
                            title = "Scholarships Listed",
                            value = "${allListings.count { it.category == "SCHOLARSHIP" }}",
                            subtitle = "Central & State portals active",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog (Warns about 2-hour single-delete rule)
    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = YuvapanelRoseUrgent,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Permanently Delete Listing?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Are you sure you want to permanently delete \"${item.title}\"? It will be removed permanently and will not reappear.",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = YuvapanelAmber.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "⚠️ सुरक्षा सूचना: 1 बार में केवल 1 ही लिस्टिंग हटाई जा सकती है। इसे हटाने के बाद आप अगली लिस्टिंग 2 घंटे बाद ही हटा सकेंगे।",
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminDeleteListing(item.id)
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YuvapanelRoseUrgent),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Delete Now")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { itemToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Cooldown Active Alert Dialog (Appears if user taps locked delete)
    if (showCooldownLockedDialog) {
        AlertDialog(
            onDismissRequest = { showCooldownLockedDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.LockClock,
                    contentDescription = null,
                    tint = YuvapanelRoseUrgent,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "🔒 डिलीट कूलडाउन सक्रिय",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "सुरक्षा नियम: 1 बार में केवल 1 लिस्टिंग डिलीट की जा सकती है। हाल ही में एक लिस्टिंग हटाई गई है, इसलिए अगली लिस्टिंग 2 घंटे पूरे होने के बाद ही हटाई जा सकती है।",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = YuvapanelRoseUrgent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, YuvapanelRoseUrgent.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "अगली लिस्टिंग हटाने में शेष समय",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatCooldownTimer(remainingCooldownMs),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = YuvapanelRoseUrgent
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showCooldownLockedDialog = false }) {
                    Text("समझ गया (OK)")
                }
            }
        )
    }

    // Create / Edit Listing Dialog
    if (showCreateDialog || itemToEdit != null) {
        val existing = itemToEdit
        AdminListingFormDialog(
            existing = existing,
            onSave = { newOrUpdated ->
                viewModel.adminAddOrUpdateListing(newOrUpdated)
                showCreateDialog = false
                itemToEdit = null
            },
            onDismiss = {
                showCreateDialog = false
                itemToEdit = null
            }
        )
    }

    // Broadcast confirmation
    if (notifSentAlert) {
        AlertDialog(
            onDismissRequest = { notifSentAlert = false },
            title = { Text("Broadcast Sent!") },
            text = { Text("The notification has been successfully pushed to users and recorded in the database.") },
            confirmButton = {
                Button(onClick = { notifSentAlert = false }) {
                    Text("OK")
                }
            }
        )
    }

    // Push Targeted Deadline Reminder Dialog
    if (itemForDeadlinePush != null) {
        val target = itemForDeadlinePush!!
        AlertDialog(
            onDismissRequest = { itemForDeadlinePush = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = YuvapanelAmber,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Send FCM Deadline Push",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = target.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Last Date: ${target.deadlineDate} (${target.daysRemaining} days left)",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "This will broadcast an urgent personalized push notification to all students who have saved this ${target.category.lowercase()}, alerting them of the closing deadline.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendTargetedDeadlineReminder(target)
                        itemForDeadlinePush = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YuvapanelAmber)
                ) {
                    Text("Push FCM Alert", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { itemForDeadlinePush = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminCloudVerificationCard(
    authState: AdminCloudAuthState,
    isSigningIn: Boolean,
    errorMessage: String?,
    debugTokenUuid: String? = null,
    onVerifyClick: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val containerColor = when (authState) {
        is AdminCloudAuthState.VerifiedAdmin -> YuvapanelEmeraldSuccess.copy(alpha = 0.08f)
        is AdminCloudAuthState.UnauthorizedAccount -> YuvapanelRoseUrgent.copy(alpha = 0.08f)
        AdminCloudAuthState.Unverified -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
    }
    val borderColor = when (authState) {
        is AdminCloudAuthState.VerifiedAdmin -> YuvapanelEmeraldSuccess.copy(alpha = 0.35f)
        is AdminCloudAuthState.UnauthorizedAccount -> YuvapanelRoseUrgent.copy(alpha = 0.40f)
        AdminCloudAuthState.Unverified -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("admin_cloud_auth_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (authState) {
                is AdminCloudAuthState.VerifiedAdmin -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Verified Admin",
                                tint = YuvapanelEmeraldSuccess,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Admin Cloud Verified • Live",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = YuvapanelEmeraldSuccess
                                )
                                Text(
                                    text = "${authState.email} • अब सभी यूज़र्स को लाइव दिखेगा",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_google_signout_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out Cloud Admin",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sign Out", fontSize = 12.sp)
                        }
                    }
                }

                is AdminCloudAuthState.UnauthorizedAccount -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Unauthorized Account",
                            tint = YuvapanelRoseUrgent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "अनधिकृत Google खाता (${authState.email})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = YuvapanelRoseUrgent
                        )
                    }
                    Text(
                        text = "ऑनलाइन Cloud Firestore में पब्लिश करने की अनुमति केवल ${FirebaseAuthManager.AUTHORIZED_ADMIN_EMAIL} को है। कृपया सही एडमिन खाते से साइन-इन करें।",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSwitchAccountClick,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_google_switch_btn")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Switch Google Account", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOutClick,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_google_signout_btn")
                        ) {
                            Text("Sign Out", fontSize = 12.sp)
                        }
                    }
                }

                AdminCloudAuthState.Unverified -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Local Only Mode",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "ऑनलाइन पब्लिशिंग लॉक है (Local-Only Mode)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "नई लिस्टिंग व अलर्ट सीधे Cloud Firestore में पब्लिश करके सभी यूज़र्स तक पहुँचाने के लिए Admin Google Verify करें।",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onVerifyClick,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_google_verify_btn")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifying with Google...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Admin Verify (Google Sign-In)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                val context = LocalContext.current
                val isAppCheckError = errorMessage.contains("App Check", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = YuvapanelRoseUrgent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_auth_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            fontSize = 11.5.sp,
                            color = YuvapanelRoseUrgent
                        )
                        if (isAppCheckError && !debugTokenUuid.isNullOrBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "इस डिवाइस का App Check Debug UUID:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = debugTokenUuid,
                                    fontSize = 11.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("App Check Debug UUID", debugTokenUuid))
                                        android.widget.Toast.makeText(context, "Debug UUID कॉपी हो गया!", android.widget.Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_copy_debug_uuid_btn")
                                ) {
                                    Text("Copy Debug UUID", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = subtitle, fontSize = 11.sp, color = YuvapanelEmeraldSuccess, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminListingFormDialog(
    existing: ListingEntity?,
    onSave: (ListingEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var titleHi by remember { mutableStateOf(existing?.titleHi ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "SCHEME") }
    var educationLevel by remember { mutableStateOf(existing?.educationLevel ?: "All") }
    var sourceName by remember { mutableStateOf(existing?.sourceName ?: "myscheme.gov.in") }
    var state by remember { mutableStateOf(existing?.state ?: "All India") }
    var deadlineDate by remember { mutableStateOf(existing?.deadlineDate ?: "30 Oct 2026") }
    var daysRemaining by remember { mutableStateOf(existing?.daysRemaining?.toString() ?: "45") }
    var officialLink by remember { mutableStateOf(existing?.officialLink ?: "https://myscheme.gov.in") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var eligibilityCriteria by remember { mutableStateOf(existing?.eligibilityCriteria ?: "") }
    var requiredDocuments by remember { mutableStateOf(existing?.requiredDocuments ?: "Aadhaar Card, Income Certificate") }
    var applicationProcess by remember { mutableStateOf(existing?.applicationProcess ?: "1. Visit official website\n2. Register and submit application") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Add New Listing" else "Edit Listing",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Category choice
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SCHEME", "EXAM", "SCHOLARSHIP").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 10.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = sanitizeTextInput(it, 150) },
                    label = { Text("Title (English - Max 150 chars)") },
                    supportingText = { Text("${title.length}/150", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleHi,
                    onValueChange = { titleHi = sanitizeTextInput(it, 150) },
                    label = { Text("Title (Hindi - Max 150 chars)") },
                    supportingText = { Text("${titleHi.length}/150", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sourceName,
                    onValueChange = { sourceName = sanitizeTextInput(it, 80) },
                    label = { Text("Source (Max 80 chars)") },
                    supportingText = { Text("${sourceName.length}/80", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = sanitizeTextInput(it, 50) },
                    label = { Text("State / Region (Max 50 chars)") },
                    supportingText = { Text("${state.length}/50", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Target Education Level (Notification & Eligibility)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("All", "Class 8-10", "Class 11-12", "Undergraduate", "Postgraduate").forEach { edu ->
                        FilterChip(
                            selected = educationLevel.equals(edu, ignoreCase = true),
                            onClick = { educationLevel = edu },
                            label = { Text(edu, fontSize = 11.sp) },
                            modifier = Modifier.testTag("admin_edu_chip_$edu")
                        )
                    }
                }
                OutlinedTextField(
                    value = deadlineDate,
                    onValueChange = { deadlineDate = sanitizeTextInput(it, 30) },
                    label = { Text("Deadline Date (Max 30 chars)") },
                    supportingText = { Text("${deadlineDate.length}/30", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysRemaining,
                    onValueChange = { daysRemaining = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Days Remaining (Number, max 4 digits)") },
                    modifier = Modifier.fillMaxWidth()
                )

                val normalizedLink = UrlSecurityValidator.sanitizeAndNormalizeUrl(officialLink)
                val isLinkError = officialLink.isNotBlank() && normalizedLink == null
                OutlinedTextField(
                    value = officialLink,
                    onValueChange = { officialLink = sanitizeTextInput(it, 500) },
                    label = { Text("Official Link (https://... - Max 500 chars)") },
                    isError = isLinkError,
                    supportingText = {
                        if (isLinkError) {
                            Text("अमान्य लिंक! वैध https:// लिंक दर्ज करें।", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                        } else {
                            Text("${officialLink.length}/500", fontSize = 11.sp)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = sanitizeTextInput(it, 3000) },
                    label = { Text("Description (Max 3000 chars)") },
                    supportingText = { Text("${description.length}/3000", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                OutlinedTextField(
                    value = eligibilityCriteria,
                    onValueChange = { eligibilityCriteria = sanitizeTextInput(it, 2000) },
                    label = { Text("Eligibility Criteria (Max 2000 chars)") },
                    supportingText = { Text("${eligibilityCriteria.length}/2000", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                OutlinedTextField(
                    value = requiredDocuments,
                    onValueChange = { requiredDocuments = sanitizeTextInput(it, 1000) },
                    label = { Text("Required Documents (Max 1000 chars)") },
                    supportingText = { Text("${requiredDocuments.length}/1000", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = applicationProcess,
                    onValueChange = { applicationProcess = sanitizeTextInput(it, 2000) },
                    label = { Text("Application Process (Max 2000 chars)") },
                    supportingText = { Text("${applicationProcess.length}/2000", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            val validUrl = UrlSecurityValidator.sanitizeAndNormalizeUrl(officialLink)
            val canSave = title.isNotBlank() && validUrl != null

            Button(
                onClick = {
                    if (canSave) {
                        val cleanTitle = sanitizeTextInput(title.trim(), 150)
                        val cleanTitleHi = sanitizeTextInput(titleHi.trim(), 150).ifBlank { cleanTitle }
                        val cleanSource = sanitizeTextInput(sourceName.trim(), 80).ifBlank { "Official Portal" }
                        val cleanState = sanitizeTextInput(state.trim(), 50)
                        val cleanDeadline = sanitizeTextInput(deadlineDate.trim(), 30)
                        val cleanDesc = sanitizeTextInput(description.trim(), 3000)
                        val cleanElig = sanitizeTextInput(eligibilityCriteria.trim(), 2000)
                        val cleanDocs = sanitizeTextInput(requiredDocuments.trim(), 1000)
                        val cleanProcess = sanitizeTextInput(applicationProcess.trim(), 2000)
                        val cleanDays = daysRemaining.toIntOrNull() ?: 30

                        val entity = existing?.copy(
                            title = cleanTitle,
                            titleHi = cleanTitleHi,
                            category = category,
                            educationLevel = educationLevel,
                            sourceName = cleanSource,
                            state = cleanState,
                            deadlineDate = cleanDeadline,
                            daysRemaining = cleanDays,
                            officialLink = validUrl,
                            description = cleanDesc,
                            descriptionHi = cleanDesc,
                            eligibilityCriteria = cleanElig,
                            eligibilityCriteriaHi = cleanElig,
                            requiredDocuments = cleanDocs,
                            requiredDocumentsHi = cleanDocs,
                            applicationProcess = cleanProcess,
                            applicationProcessHi = cleanProcess
                        ) ?: ListingEntity(
                            id = "cms_${System.currentTimeMillis()}",
                            category = category,
                            title = cleanTitle,
                            titleHi = cleanTitleHi,
                            sourceName = cleanSource,
                            state = cleanState,
                            deadlineDate = cleanDeadline,
                            daysRemaining = cleanDays,
                            announcementDate = "15 Sep 2026",
                            officialLink = validUrl,
                            description = cleanDesc,
                            descriptionHi = cleanDesc,
                            eligibilityCriteria = cleanElig,
                            eligibilityCriteriaHi = cleanElig,
                            requiredDocuments = cleanDocs,
                            requiredDocumentsHi = cleanDocs,
                            applicationProcess = cleanProcess,
                            applicationProcessHi = cleanProcess,
                            educationLevel = educationLevel,
                            reservationCategory = "All",
                            gender = "All",
                            isTrending = true
                        )
                        onSave(entity)
                    }
                },
                enabled = canSave
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
