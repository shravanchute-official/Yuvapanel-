package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.LabhXViewModel
import com.example.ui.components.EDUCATION_LEVELS
import com.example.ui.components.FilterSectionHeader
import com.example.ui.components.GENDERS
import com.example.ui.components.INDIAN_STATES
import com.example.ui.components.RESERVATION_CATEGORIES
import com.example.ui.util.Strings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: LabhXViewModel,
    onNavigateNotifications: () -> Unit,
    onNavigateAdmin: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateAuth: () -> Unit = {},
    onNavigateDataSources: () -> Unit = {},
    onNavigatePrivacyPolicy: () -> Unit = {},
    onNavigateDeveloperGuide: () -> Unit = {}
) {
    val context = LocalContext.current
    val userProfile by viewModel.userProfile.collectAsState()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsState()
    val isDeveloperModeEnabled by viewModel.isDeveloperModeEnabled.collectAsState()
    val isHindi = userProfile.preferredLanguage == "HI"

    var isEditing by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapMillis by remember { mutableLongStateOf(0L) }
    var editState by remember { mutableStateOf(userProfile.selectedState) }
    var editEdu by remember { mutableStateOf(userProfile.selectedEducationLevel) }
    var editCat by remember { mutableStateOf(userProfile.selectedReservationCategory) }
    var editGender by remember { mutableStateOf(userProfile.selectedGender) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = Strings.get("profile", isHindi),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    if (isEditing) {
                        IconButton(
                            onClick = {
                                viewModel.completeOnboarding(editState, editEdu, editCat, editGender)
                                isEditing = false
                            },
                            modifier = Modifier.testTag("save_profile_button")
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = "Save")
                        }
                    } else {
                        IconButton(
                            onClick = {
                                editState = userProfile.selectedState
                                editEdu = userProfile.selectedEducationLevel
                                editCat = userProfile.selectedReservationCategory
                                editGender = userProfile.selectedGender
                                isEditing = true
                            },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit")
                        }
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Authentication Status Card (Phone Number)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_auth_card")
            ) {
                if (userProfile.isAuthenticated) {
                    val primaryIdentifier = when {
                        userProfile.userName.isNotBlank() -> userProfile.userName
                        userProfile.phoneNumber.isNotBlank() -> "+91 ${userProfile.phoneNumber}"
                        else -> if (isHindi) "सक्रिय विद्यार्थी" else "Student Profile"
                    }
                    val secondaryIdentifier = when {
                        userProfile.phoneNumber.isNotBlank() && "+91 ${userProfile.phoneNumber}" != primaryIdentifier -> "+91 ${userProfile.phoneNumber}"
                        else -> if (isHindi) "सक्रिय छात्र प्रोफाइल" else "Active Student Profile"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFEFF6FF),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = primaryIdentifier,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Active",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = secondaryIdentifier,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.logoutUser(context) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("profile_logout_button")
                        ) {
                            Text(
                                text = if (isHindi) "लॉगआउट" else "Logout",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFEFF6FF),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (isHindi) "छात्र प्रोफाइल साइन इन" else "Student Profile Sign In",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isHindi) "नाम व संपर्क विवरण सेव करने के लिए" else "Save your name & contact locally",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = onNavigateAuth,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("profile_login_button")
                        ) {
                            Text(
                                text = if (isHindi) "साइन इन" else "Sign In",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // User Header Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "Yuvapanel छात्र प्रोफाइल" else "Yuvapanel Student Profile",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "${userProfile.selectedEducationLevel} • ${userProfile.selectedState}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Category: ${userProfile.selectedReservationCategory}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Language Selection Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isHindi) "ऐप की भाषा (Language)" else "App Language",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = userProfile.preferredLanguage == "HI",
                            onClick = { viewModel.setPreferredLanguage("HI") },
                            label = { Text("🇮🇳 हिंदी (Hindi)", fontSize = 13.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = userProfile.preferredLanguage == "EN",
                            onClick = { viewModel.setPreferredLanguage("EN") },
                            label = { Text("English", fontSize = 13.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Profile Criteria / Preferences (Editable mode or read mode)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "योग्यता एवं प्राथमिकताएं" else "Eligibility & Targeting Preferences",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!isEditing) {
                            Text(
                                text = if (isHindi) "बदलें (Edit)" else "Edit",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { isEditing = true }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (isEditing) {
                        // Edit controls
                        FilterSectionHeader(title = Strings.get("state_label", isHindi))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            INDIAN_STATES.forEach { state ->
                                FilterChip(
                                    selected = editState == state,
                                    onClick = { editState = state },
                                    label = { Text(state, fontSize = 11.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        FilterSectionHeader(title = Strings.get("education_label", isHindi))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EDUCATION_LEVELS.filter { it != "All" }.forEach { edu ->
                                FilterChip(
                                    selected = editEdu == edu,
                                    onClick = { editEdu = edu },
                                    label = { Text(edu, fontSize = 11.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        FilterSectionHeader(title = Strings.get("category_label", isHindi))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RESERVATION_CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = editCat == cat,
                                    onClick = { editCat = cat },
                                    label = { Text(cat, fontSize = 11.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                viewModel.completeOnboarding(editState, editEdu, editCat, editGender)
                                isEditing = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (isHindi) "सहेजें (Save Changes)" else "Save Changes")
                        }
                    } else {
                        // Read-only info rows
                        ProfileInfoRow(
                            label = Strings.get("state_label", isHindi),
                            value = userProfile.selectedState
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        ProfileInfoRow(
                            label = Strings.get("education_label", isHindi),
                            value = userProfile.selectedEducationLevel
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        ProfileInfoRow(
                            label = Strings.get("category_label", isHindi),
                            value = userProfile.selectedReservationCategory
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        ProfileInfoRow(
                            label = Strings.get("gender_label", isHindi),
                            value = userProfile.selectedGender
                        )
                    }
                }
            }

            // Quick Nav Links: Notifications Settings & Admin CMS & Data Sources
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    ProfileMenuRow(
                        icon = Icons.Default.AccountBalance,
                        title = if (isHindi) "आधिकारिक सरकारी डेटा स्रोत (Data Sources)" else "Official Government Data Sources",
                        isLocked = false,
                        onClick = onNavigateDataSources
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ProfileMenuRow(
                        icon = Icons.Default.Notifications,
                        title = if (isHindi) "सूचनाएं एवं रिमाइंडर सेटिंग्स" else "Notification & Alert Settings",
                        onClick = onNavigateNotifications
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ProfileMenuRow(
                        icon = Icons.Default.AdminPanelSettings,
                        title = if (isHindi) "एडमिन सीएमएस पोर्टल (CMS Panel)" else "Admin Content Management Panel",
                        isLocked = true,
                        onClick = onNavigateAdmin
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ProfileMenuRow(
                        icon = Icons.Default.Security,
                        title = if (isHindi) "गोपनीयता नीति (Privacy Policy)" else "Privacy Policy",
                        onClick = onNavigatePrivacyPolicy
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    ProfileMenuRow(
                        icon = Icons.Default.DeleteForever,
                        title = if (isHindi) "खाता और डेटा डिलीट करें (Delete Account)" else "Delete Account & Data",
                        tintColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("profile_delete_account_row"),
                        onClick = { showDeleteAccountDialog = true }
                    )
                }
            }

            // Official Verification & Portals Info
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.testTag("official_sources_info_card")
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
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isHindi) "आधिकारिक डेटा स्रोत संदर्भ" else "Official Source References",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // 1. Scholarships
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isHindi) "1. छात्रवृत्तियां (Scholarships):" else "1. Scholarships:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• National Scholarship Portal (NSP)\n• MP Scholarship Portal (2.0) या MPTAAS पोर्टल\n• MahaDBT Portal",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }

                    // 2. Govt Schemes
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isHindi) "2. सरकारी योजनाएं (Govt Schemes):" else "2. Govt Schemes:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• myscheme.gov.in\n• india.gov.in\n• Aaple Sarkar Portal\n• MP e-District Services Portal",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }

                    // 3. Government Exams
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isHindi) "3. प्रतियोगी परीक्षाएं (Govt Exams):" else "3. Government Exams:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• NTA Portal\n• SSC Portal\n• MPPSC और MP ESB (peb.mp.gov.in)\n• MPSC Official Website\n• MahaCET Cell\n• MP Online Portal",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = onNavigateDataSources,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Official Source Reference",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isHindi) "सभी आधिकारिक पोर्टल व डायरेक्ट लिंक देखें" else "View All Portals & Direct Links",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = if (isDeveloperModeEnabled) {
                            "Yuvapanel v1.0.0 • Developer Mode Active"
                        } else {
                            "Yuvapanel v1.0.0 • Made with ❤️ for Indian Students"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (isDeveloperModeEnabled) {
                                    viewModel.showToastMessage(
                                        if (isHindi) "डेवलपर मोड पहले से सक्रिय है।" else "Developer Mode is already active."
                                    )
                                } else {
                                    val now = System.currentTimeMillis()
                                    val nextCount = if (now - lastVersionTapMillis <= 2500L) {
                                        versionTapCount + 1
                                    } else {
                                        1
                                    }
                                    lastVersionTapMillis = now
                                    if (nextCount >= 7) {
                                        versionTapCount = 0
                                        viewModel.setDeveloperModeEnabled(true)
                                    } else {
                                        versionTapCount = nextCount
                                        if (nextCount >= 3) {
                                            val remaining = 7 - nextCount
                                            viewModel.showToastMessage(
                                                if (isHindi)
                                                    "डेवलपर मोड अनलॉक करने के लिए $remaining टैप बाकी हैं।"
                                                else
                                                    "You are now $remaining steps away from unlocking Developer Mode."
                                            )
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                            .testTag("profile_version_footer")
                    )
                }
            }

            // Developer Options Card (revealed only after unlocking Developer Mode)
            AnimatedVisibility(visible = isDeveloperModeEnabled) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("developer_options_card")
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isHindi) "डेवलपर विकल्प (Developer Options)" else "Developer Options",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF047857),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ProfileMenuRow(
                            icon = Icons.Default.Terminal,
                            title = if (isHindi) "Firebase App Check डिबग टोकन गाइड" else "Firebase App Check Debug Token Guide",
                            modifier = Modifier.testTag("open_developer_appcheck_guide_row"),
                            onClick = onNavigateDeveloperGuide
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isHindi) "टेस्टिंग पूर्ण होने पर छिपाएं" else "Hide Developer Options",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { viewModel.setDeveloperModeEnabled(false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("disable_developer_mode_button")
                            ) {
                                Text(
                                    text = if (isHindi) "बंद करें" else "Lock & Hide",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingAccount) showDeleteAccountDialog = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = if (isHindi) "खाता और सारा डेटा डिलीट करें?" else "Delete Account & All Data?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isHindi)
                        "यह कार्रवाई स्थायी है। इससे आपका प्रोफाइल, सहेजी गई योजनाएं (बुकमार्क), खोज इतिहास, स्थानीय सूचनाएं और जुड़ा हुआ क्लाउड खाता/डेटा हमेशा के लिए डिलीट हो जाएगा।"
                    else
                        "This action is permanent. It will erase your profile preferences, saved bookmarks, search history, notifications, and any linked cloud account and saved cloud records.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccountAndData(context) {
                            showDeleteAccountDialog = false
                        }
                    },
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("delete_account_confirm_button")
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(if (isHindi) "हाँ, डिलीट करें" else "Delete Everything")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountDialog = false },
                    enabled = !isDeletingAccount,
                    modifier = Modifier.testTag("delete_account_cancel_button")
                ) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            },
            modifier = Modifier.testTag("delete_account_confirm_dialog")
        )
    }
}

@Composable
fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun ProfileMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    tintColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tintColor, modifier = Modifier.size(20.dp))
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (tintColor == MaterialTheme.colorScheme.error) tintColor else MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isLocked) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFEFF6FF)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "PIN",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
    }
}
