package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ListingEntity
import com.example.ui.LabhXViewModel
import com.example.ui.components.AdBannerFooter
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.ListingCard
import com.example.ui.components.SearchHeader
import com.example.ui.theme.LabhAmber
import com.example.ui.theme.LabhBlueActive
import com.example.ui.theme.LabhRoseUrgent
import com.example.ui.util.Strings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: LabhXViewModel,
    onListingClick: (ListingEntity) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateNotifications: () -> Unit = {},
    onNavigateAdmin: () -> Unit = {},
    onNavigateDataSources: () -> Unit = {}
) {
    val filterState by viewModel.filterState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filteredListings by viewModel.filteredListings.collectAsState()
    val trendingListings by viewModel.trendingListings.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()

    val isHindi = userProfile.preferredLanguage == "HI"
    val networkStatus by viewModel.networkStatus.collectAsState()
    val isRetryingNetwork by viewModel.isRetryingNetwork.collectAsState()

    var showFilterSheet by remember { mutableStateOf(false) }

    val categoryChips = remember(isHindi) {
        listOf(
            CategoryFilterChipItem(
                key = "ALL",
                label = Strings.get("all_categories", isHindi),
                icon = Icons.Default.Apps,
                testTag = "category_chip_all"
            ),
            CategoryFilterChipItem(
                key = "SCHEME",
                label = Strings.get("govt_schemes", isHindi),
                icon = Icons.Default.AccountBalance,
                testTag = "category_chip_scheme"
            ),
            CategoryFilterChipItem(
                key = "EXAM",
                label = Strings.get("exams", isHindi),
                icon = Icons.AutoMirrored.Filled.Assignment,
                testTag = "category_chip_exam"
            ),
            CategoryFilterChipItem(
                key = "SCHOLARSHIP",
                label = Strings.get("scholarships", isHindi),
                icon = Icons.Default.School,
                testTag = "category_chip_scholarship"
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // App Top Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Logo & Name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(id = R.drawable.ic_yuvapanel_logo),
                        contentDescription = "Yuvapanel",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Column {
                        Text(
                            text = "Yuvapanel",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = Strings.get("tagline", isHindi),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Actions: Language Toggle, Notification Bell, Admin Icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Language Switcher Chip
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clickable {
                                viewModel.setPreferredLanguage(if (isHindi) "EN" else "HI")
                            }
                            .testTag("language_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isHindi) "हिंदी" else "EN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Official Source References shortcut
                    IconButton(
                        onClick = onNavigateDataSources,
                        modifier = Modifier.testTag("data_sources_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = if (isHindi) "आधिकारिक डेटा स्रोत" else "Official Data Sources",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                }
            }
        }

        // Search Bar with Auto-suggest & History (backed by local Room database)
        SearchHeader(
            searchQuery = searchQuery,
            onSearchChange = { viewModel.setSearchQuery(it) },
            onSearchExecute = { viewModel.executeSearch(it) },
            filterState = filterState,
            onOpenFilter = { showFilterSheet = true },
            recentSearches = recentSearches,
            onClearHistory = { viewModel.clearSearchHistory() },
            onDeleteHistoryItem = { viewModel.deleteSearchQuery(it) },
            isHindi = isHindi
        )

        // Category Filter Chips Row: All | Government Schemes | Exams | Scholarships
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_chips_row"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(categoryChips, key = { it.key }) { chip ->
                        val isSelected = filterState.category.equals(chip.key, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectCategoryFilter(chip.key) },
                            label = {
                                Text(
                                    text = chip.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = chip.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                iconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag(chip.testTag)
                        )
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    thickness = 1.dp
                )
            }
        }

        // Content Listing
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Google Play Policy Compliance: Compact Always-Visible 2-Line Non-Government Disclaimer Box
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gov_disclaimer_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Disclaimer",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(15.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (isHindi)
                                    "यह ऐप किसी भी सरकारी संस्था या विभाग से संबद्ध नहीं है। जानकारी आधिकारिक सरकारी पोर्टल्स से संकलित की जाती है।"
                                else
                                    "Not affiliated with any government agency or department. Information is aggregated from official government portals.",
                                fontSize = 11.sp,
                                lineHeight = 14.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isHindi) "आधिकारिक स्रोत संदर्भ →" else "Official Source Reference →",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { onNavigateDataSources() }
                                    .testTag("view_sources_disclaimer_button")
                            )
                        }
                    }
                }
            }

            // "Trending/Deadline Near" Section at Top (Acceptance Criteria 6.1)
            if (trendingListings.isNotEmpty() && searchQuery.isEmpty()) {
                item {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = LabhRoseUrgent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = Strings.get("trending", isHindi),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(end = 8.dp)
                        ) {
                            items(trendingListings, key = { it.id }) { item ->
                                TrendingMiniCard(
                                    listing = item,
                                    isHindi = isHindi,
                                    onClick = { onListingClick(item) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }

            // Empty state if no matching items or when offline/slow internet
            if (filteredListings.isEmpty()) {
                item {
                    if (networkStatus == com.example.util.NetworkStatus.UNAVAILABLE || networkStatus == com.example.util.NetworkStatus.SLOW) {
                        com.example.ui.components.NoInternetView(
                            isHindi = isHindi,
                            isSlowConnection = networkStatus == com.example.util.NetworkStatus.SLOW,
                            isRetrying = isRetryingNetwork,
                            onRetry = { viewModel.retryNetworkConnection() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterListOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = Strings.get("no_items_found", isHindi),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { viewModel.resetFilters() },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(text = Strings.get("clear_filters", isHindi))
                            }
                        }
                    }
                }
            } else {
                items(filteredListings, key = { it.id }) { listing ->
                    ListingCard(
                        listing = listing,
                        isHindi = isHindi,
                        onCardClick = { onListingClick(listing) },
                        onBookmarkClick = { viewModel.toggleBookmark(listing) }
                    )
                }
            }
        }

        // Bottom banner ad placement (Section 6.6 & FR-10)
        AdBannerFooter()
    }

    // Filter Sheet
    if (showFilterSheet) {
        FilterBottomSheet(
            currentFilter = filterState,
            isHindi = isHindi,
            onApply = { viewModel.updateFilters(it) },
            onReset = { viewModel.resetFilters() },
            onDismiss = { showFilterSheet = false }
        )
    }
}

private data class CategoryFilterChipItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun TrendingMiniCard(
    listing: ListingEntity,
    isHindi: Boolean,
    onClick: () -> Unit
) {
    val title = if (isHindi) listing.titleHi else listing.title
    val isExpired = listing.daysRemaining <= 0
    val isUrgent = listing.daysRemaining in 1..7

    Card(
        modifier = Modifier
            .width(260.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("trending_card_${listing.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = when {
                        isExpired -> MaterialTheme.colorScheme.errorContainer
                        isUrgent -> LabhRoseUrgent
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    val badgeText = when {
                        isExpired -> if (isHindi) "समाप्त (Expired)" else "Expired"
                        isUrgent -> if (isHindi) "🚨 ${listing.daysRemaining} दिन शेष" else "🚨 ${listing.daysRemaining} days left"
                        else -> "Trending"
                    }
                    val badgeTextColor = when {
                        isExpired -> MaterialTheme.colorScheme.onErrorContainer
                        isUrgent -> Color.White
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = listing.state,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = listing.sourceName,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = listing.deadlineDate,
                    fontSize = 10.sp,
                    color = if (isUrgent) LabhRoseUrgent else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
