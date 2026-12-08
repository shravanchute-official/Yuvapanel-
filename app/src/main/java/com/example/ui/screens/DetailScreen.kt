package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.util.CalendarReminderSchedule
import com.example.util.CalendarSyncHelper
import com.example.util.ShareCardHelper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.ListingEntity
import com.example.ui.components.AdBannerFooter
import com.example.ui.theme.LabhAmber
import com.example.ui.theme.LabhRoseUrgent
import com.example.ui.util.Strings
import com.example.util.UrlSecurityValidator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    listing: ListingEntity,
    isHindi: Boolean,
    onBackClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showExternalLinkWarning by remember { mutableStateOf<String?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    val title = if (isHindi) listing.titleHi else listing.title
    val description = if (isHindi) listing.descriptionHi else listing.description
    val eligibility = if (isHindi) listing.eligibilityCriteriaHi else listing.eligibilityCriteria
    val documents = if (isHindi) listing.requiredDocumentsHi else listing.requiredDocuments
    val process = if (isHindi) listing.applicationProcessHi else listing.applicationProcess
    val isUrgent = listing.daysRemaining <= 7

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = listing.sourceName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showShareSheet = true },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share"
                        )
                    }
                    IconButton(
                        onClick = onBookmarkToggle,
                        modifier = Modifier.testTag("detail_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (listing.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (listing.isSaved) "Unsave" else "Save",
                            tint = if (listing.isSaved) LabhAmber else MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            // Persistent bottom Apply & Official Redirection Bar with Ad Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_bottom_apply_bar"),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AdBannerFooter()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                    Text(
                        text = Strings.get("apply_external_notice", isHindi),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showShareSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_bottom_share_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = Strings.get("share", isHindi), fontSize = 13.sp)
                        }

                        Button(
                            onClick = {
                                val sanitized = UrlSecurityValidator.sanitizeAndNormalizeUrl(listing.officialLink)
                                if (sanitized == null) {
                                    android.widget.Toast.makeText(
                                        context,
                                        if (isHindi) "अमान्य या असुरक्षित यूआरएल लिंक!" else "Invalid or unsafe URL link!",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                } else if (UrlSecurityValidator.isVerifiedGovernmentDomain(sanitized)) {
                                    openExternalBrowser(context, sanitized)
                                } else {
                                    showExternalLinkWarning = sanitized
                                }
                            },
                            modifier = Modifier
                                .weight(1.8f)
                                .height(48.dp)
                                .testTag("official_apply_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = Strings.get("apply_now", isHindi), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    },
    modifier = modifier.fillMaxSize()
) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Source & Verification Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = listing.sourceName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = listing.state,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Title
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 26.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Key Dates Card (Last Date + Announcement Date)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isUrgent) LabhRoseUrgent.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = if (isUrgent) androidx.compose.foundation.BorderStroke(1.dp, LabhRoseUrgent.copy(alpha = 0.5f)) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = Strings.get("last_date", isHindi),
                                fontSize = 11.sp,
                                color = if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${listing.deadlineDate} (${listing.daysRemaining} ${Strings.get("days_left", isHindi)})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Strings.get("announced", isHindi),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = listing.announcementDate,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    HorizontalDivider(color = (if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.outline).copy(alpha = 0.2f))

                    // 1-Click Add to Phone Calendar Action Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCalendarDialog = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("add_to_calendar_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                tint = if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isHindi) "फोन कैलेंडर में रिमाइंडर जोड़ें (Add to Calendar)" else "Add Deadline Reminder to Phone Calendar",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.AddAlert,
                            contentDescription = null,
                            tint = if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Overview Section
            DetailSectionHeader(
                icon = Icons.Default.Info,
                title = if (isHindi) "विवरण (Overview)" else "Overview"
            )
            Text(
                text = description,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 21.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Eligibility Criteria (Bullet points)
            DetailSectionHeader(
                icon = Icons.Default.CheckCircle,
                title = Strings.get("eligibility", isHindi)
            )
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    eligibility.split("\n").forEach { bullet ->
                        if (bullet.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = "•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(
                                    text = bullet.removePrefix("•").trim(),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Required Documents Section
            DetailSectionHeader(
                icon = Icons.Default.Description,
                title = Strings.get("documents", isHindi)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                documents.split(",").forEach { doc ->
                    if (doc.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "📄 ${doc.trim()}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Application Process (Step-by-Step)
            DetailSectionHeader(
                icon = Icons.Default.FormatListNumbered,
                title = Strings.get("process", isHindi)
            )
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    process.split("\n").forEach { step ->
                        if (step.isNotBlank()) {
                            Text(
                                text = step,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Google Play Compliance: Source reference & non-government disclaimer (expanded by default)
            var isDisclaimerExpanded by remember { mutableStateOf(true) }

            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .animateContentSize()
                    .clickable { isDisclaimerExpanded = !isDisclaimerExpanded }
                    .testTag("detail_legal_disclaimer")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = if (isDisclaimerExpanded) 10.dp else 7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Disclaimer",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isHindi) "वैधानिक अस्वीकरण एवं आधिकारिक स्रोत संदर्भ" else "Legal Disclaimer & Official Source Reference",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isDisclaimerExpanded) {
                                    if (isHindi) "कम करें" else "Less"
                                } else {
                                    if (isHindi) "विवरण" else "Details"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (isDisclaimerExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isDisclaimerExpanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (isDisclaimerExpanded) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isHindi)
                                "यह ऐप किसी भी सरकारी संस्था या विभाग से संबद्ध नहीं है। यह जानकारी ${listing.sourceName} के आधिकारिक सार्वजनिक पोर्टल (${listing.officialLink}) से संकलित की जाती है। कृपया अंतिम पुष्टि के लिए आधिकारिक वेबसाइट अवश्य देखें।"
                            else
                                "This app is not affiliated with any government agency or department. Information is aggregated from the official public portal of ${listing.sourceName} (${listing.officialLink}). Always verify final details on the official website.",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // External Non-Government Website Phishing / Trust Warning Dialog
    showExternalLinkWarning?.let { targetUrl ->
        val host = UrlSecurityValidator.extractHost(targetUrl)
        AlertDialog(
            onDismissRequest = { showExternalLinkWarning = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Warning",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (isHindi) "⚠️ बाहरी वेबसाइट चेतावनी" else "⚠️ External Website Notice",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isHindi)
                            "यह लिंक एक बाहरी वेबसाइट ($host) पर ले जाता है, जो आधिकारिक सरकारी (.gov.in / .nic.in) पोर्टल नहीं है।"
                        else
                            "This link directs to an external domain ($host), which is not an official government (.gov.in / .nic.in) portal.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isHindi)
                            "सुरक्षा सलाह: किसी भी गैर-सरकारी वेबसाइट पर कोई भी संवेदनशील व्यक्तिगत डेटा, पासवर्ड या शुल्क देने से पहले इसकी प्रामाणिकता अवश्य जांच लें।"
                        else
                            "Security Advisory: Verify the authenticity of this portal before sharing any personal documents, passwords, or paying fees.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toOpen = showExternalLinkWarning
                        showExternalLinkWarning = null
                        if (toOpen != null) {
                            openExternalBrowser(context, toOpen)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(text = if (isHindi) "वेबसाइट खोलें (Proceed)" else "Proceed to Website")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showExternalLinkWarning = null }) {
                    Text(text = if (isHindi) "वापस जाएं (Cancel)" else "Cancel")
                }
            }
        )
    }

    if (showShareSheet) {
        ShareOpportunityBottomSheet(
            listing = listing,
            isHindi = isHindi,
            onDismiss = { showShareSheet = false }
        )
    }

    if (showCalendarDialog) {
        CalendarScheduleDialog(
            listing = listing,
            isHindi = isHindi,
            onDismiss = { showCalendarDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareOpportunityBottomSheet(
    listing: ListingEntity,
    isHindi: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shareCardText = remember(listing, isHindi) {
        ShareCardHelper.buildShareMessage(listing, isHindi)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("share_opportunity_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF25D366).copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color(0xFF1EBE5D),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = if (isHindi) "व्हाट्सएप / टेलीग्राम शेयर कार्ड" else "Share via WhatsApp / Telegram",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isHindi) "साथियों को आधिकारिक जानकारी फॉरवर्ड करें" else "Share verified opportunity with friends & groups",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Message Preview Card
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_preview_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isHindi) "कार्ड पूर्वावलोकन (Preview):" else "Message Preview:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = shareCardText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 8
                    )
                }
            }

            // Direct WhatsApp Share Button
            Button(
                onClick = {
                    ShareCardHelper.shareToWhatsApp(context, shareCardText, isHindi)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_whatsapp_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF25D366),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHindi) "WhatsApp पर शेयर करें" else "Share to WhatsApp",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            // Direct Telegram Share Button
            Button(
                onClick = {
                    ShareCardHelper.shareToTelegram(context, shareCardText, isHindi)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_telegram_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF229ED9),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHindi) "Telegram पर शेयर करें" else "Share to Telegram",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            // Row with Copy Text & Universal Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        ShareCardHelper.copyToClipboard(context, shareCardText, isHindi)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("copy_share_text_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindi) "कॉपी करें" else "Copy Text",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        ShareCardHelper.shareGeneric(context, shareCardText, isHindi)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("share_other_apps_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindi) "अन्य ऐप्स" else "Other Apps",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CalendarScheduleDialog(
    listing: ListingEntity,
    isHindi: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedMinutes by remember {
        mutableStateOf(CalendarSyncHelper.DEFAULT_REMINDER_SCHEDULES.map { it.minutesBeforeDeadline }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = if (isHindi) "फोन कैलेंडर में सिंक करें" else "Sync to Phone Calendar",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isHindi)
                        "अंतिम तिथि (${listing.deadlineDate}) से पहले कब-कब अलार्म रिमाइंडर चाहिए, चुनें:"
                    else
                        "Select notification alarms before the deadline (${listing.deadlineDate}):",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // List of customizable reminder schedules
                CalendarSyncHelper.DEFAULT_REMINDER_SCHEDULES.forEach { schedule ->
                    val isChecked = selectedMinutes.contains(schedule.minutesBeforeDeadline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedMinutes = if (isChecked) {
                                    selectedMinutes - schedule.minutesBeforeDeadline
                                } else {
                                    selectedMinutes + schedule.minutesBeforeDeadline
                                }
                            }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedMinutes = if (checked) {
                                    selectedMinutes + schedule.minutesBeforeDeadline
                                } else {
                                    selectedMinutes - schedule.minutesBeforeDeadline
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Column {
                            Text(
                                text = if (isHindi) schedule.titleHi else schedule.titleEn,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isHindi) schedule.subtitleHi else schedule.subtitleEn,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    CalendarSyncHelper.syncWithCalendar(
                        context = context,
                        listing = listing,
                        isHindi = isHindi,
                        selectedReminderMinutes = selectedMinutes.toList()
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_calendar_sync_button"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHindi) "कैलेंडर में जोड़ें" else "Add to Calendar",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(text = if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}


@Composable
fun DetailSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun openExternalBrowser(context: Context, url: String) {
    try {
        val sanitizedUrl = UrlSecurityValidator.sanitizeAndNormalizeUrl(url)
        if (sanitizedUrl == null) {
            android.widget.Toast.makeText(context, "Cannot open invalid URL: $url", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, sanitizedUrl.toUri()).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        android.widget.Toast.makeText(context, "Cannot open browser: $url", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun shareListingDirect(context: Context, listing: ListingEntity, isHindi: Boolean) {
    val title = if (isHindi) listing.titleHi else listing.title
    val shareBody = buildString {
        append("📢 *Yuvapanel Official Notification*\n\n")
        append("*$title*\n")
        append("🏛️ Source: ${listing.sourceName}\n")
        append("⏳ Last Date: ${listing.deadlineDate}\n")
        append("🔗 Official Apply Link: ${listing.officialLink}\n\n")
        append("Found via Yuvapanel App!")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    context.startActivity(Intent.createChooser(intent, if (isHindi) "शेयर करें" else "Share via"))
}
