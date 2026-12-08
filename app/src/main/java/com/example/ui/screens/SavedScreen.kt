package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ListingEntity
import com.example.data.sync.SyncState
import com.example.ui.LabhXViewModel
import com.example.ui.components.AdBannerFooter
import com.example.ui.components.ListingCard
import com.example.ui.theme.LabhBlueActive
import com.example.ui.util.Strings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(
    viewModel: LabhXViewModel,
    onListingClick: (ListingEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val savedListings by viewModel.savedListings.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val isHindi = userProfile.preferredLanguage == "HI"

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }

    val filteredSaved = savedListings.filter { item ->
        val matchCategory = selectedCategoryFilter == "ALL" || item.category.equals(selectedCategoryFilter, ignoreCase = true)
        val matchQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.titleHi.contains(searchQuery, ignoreCase = true) ||
                item.description.contains(searchQuery, ignoreCase = true)
        matchCategory && matchQuery
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmarks,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = Strings.get("saved", isHindi) + " (${savedListings.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.syncSavedWithCloud() },
                        modifier = Modifier.testTag("sync_cloud_button")
                    ) {
                        when (syncState) {
                            is SyncState.Syncing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            is SyncState.Success -> {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = "Cloud Synced",
                                    tint = Color(0xFF16A34A)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.CloudSync,
                                    contentDescription = "Sync with Cloud Firestore",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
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
        ) {
            // Search and Category Filter for Saved items
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (isHindi) "सहेजे गए में खोजें..." else "Search saved items...", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_search_field")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Category Filters
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == "ALL",
                        onClick = { selectedCategoryFilter = "ALL" },
                        label = { Text("All", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = selectedCategoryFilter == "SCHEME",
                        onClick = { selectedCategoryFilter = "SCHEME" },
                        label = { Text(Strings.get("schemes", isHindi), fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = selectedCategoryFilter == "EXAM",
                        onClick = { selectedCategoryFilter = "EXAM" },
                        label = { Text(Strings.get("exams", isHindi), fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = selectedCategoryFilter == "SCHOLARSHIP",
                        onClick = { selectedCategoryFilter = "SCHOLARSHIP" },
                        label = { Text(Strings.get("scholarships", isHindi), fontSize = 11.sp) }
                    )
                }

                // Cloud Sync Status Bar
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (syncState) {
                        is SyncState.Syncing -> Color(0xFFEFF6FF)
                        is SyncState.Success -> Color(0xFFF0FDF4)
                        is SyncState.Error -> Color(0xFFFFF7ED)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when (syncState) {
                                    is SyncState.Syncing -> Icons.Default.Sync
                                    is SyncState.Success -> Icons.Default.CloudDone
                                    is SyncState.Error -> Icons.Default.CloudOff
                                    else -> Icons.Default.CloudQueue
                                },
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = when (syncState) {
                                    is SyncState.Syncing -> LabhBlueActive
                                    is SyncState.Success -> Color(0xFF16A34A)
                                    is SyncState.Error -> Color(0xFFD97706)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = when (syncState) {
                                    is SyncState.Syncing -> if (isHindi) "क्लाउड फायरस्टोर से सिंक हो रहा है..." else "Syncing with Firestore..."
                                    is SyncState.Success -> if (isHindi) "क्लाउड सिंक संपन्न (${(syncState as SyncState.Success).syncedCount} सहेजे गए)" else "Cloud Synced (${(syncState as SyncState.Success).syncedCount} items)"
                                    is SyncState.Error -> {
                                        val err = syncState as SyncState.Error
                                        if (err.isConfigMissing) {
                                            if (isHindi) "लोकल रूम सक्रिय (क्लाउड फायरस्टोर तैयार)" else "Local Room Active (Firestore Ready)"
                                        } else {
                                            err.message
                                        }
                                    }
                                    else -> if (isHindi) "रूम डेटाबेस और फायरस्टोर बैकअप" else "Room & Firestore Backup"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        TextButton(
                            onClick = { viewModel.syncSavedWithCloud() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(
                                text = if (isHindi) "सिंक करें" else "Sync",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Personalized FCM Deadline Alerts Status
                if (savedListings.isNotEmpty()) {
                    val urgentCount = savedListings.count { it.daysRemaining <= 7 }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (urgentCount > 0) Color(0xFFFEF2F2) else Color(0xFFFFFBEB),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (urgentCount > 0) Color(0xFFDC2626) else Color(0xFFD97706),
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi)
                                        "FCM डेडलाइन पुश अलर्ट्स सक्रिय"
                                    else
                                        "FCM Deadline Alerts Active",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (urgentCount > 0) Color(0xFFB91C1C) else Color(0xFF92400E)
                                )
                                Text(
                                    text = if (urgentCount > 0) {
                                        if (isHindi)
                                            "⚠️ $urgentCount सहेजे गए अवसरों की अंतिम तिथि 7 दिनों के भीतर है! समय पर आवेदन करें।"
                                        else
                                            "⚠️ $urgentCount saved opportunities have closing deadlines within 7 days!"
                                    } else {
                                        if (isHindi)
                                            "आपके सहेजे गए सभी अवसरों की अंतिम तिथि से 7 दिन, 3 दिन व 1 दिन पहले स्वचालित पुश अलर्ट मिलेंगे।"
                                        else
                                            "Automated push reminders will be delivered 7 days, 3 days, and 1 day before closing dates."
                                    },
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    color = if (urgentCount > 0) Color(0xFF991B1B) else Color(0xFF78350F)
                                )
                            }
                        }
                    }
                }
            }

            if (filteredSaved.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isHindi) "कोई सहेजी गई जानकारी नहीं है" else "No saved items yet",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isHindi) "योजनाओं या परीक्षाओं के कार्ड पर बुकमार्क आइकन दबाकर उन्हें यहां जोड़ें।" else "Tap the bookmark icon on any scheme or exam card to save it here for quick reference.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                        lineHeight = 18.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filteredSaved, key = { it.id }) { item ->
                        ListingCard(
                            listing = item,
                            isHindi = isHindi,
                            onCardClick = { onListingClick(item) },
                            onBookmarkClick = { viewModel.toggleBookmark(item) }
                        )
                    }
                }
            }

            // Bottom banner ad placement (AdMob)
            AdBannerFooter()
        }
    }
}
