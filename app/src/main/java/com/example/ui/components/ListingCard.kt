package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ListingEntity
import com.example.ui.theme.LabhAmber
import com.example.ui.theme.LabhBluePrimary
import com.example.ui.theme.LabhRoseUrgent

@Composable
fun ListingCard(
    listing: ListingEntity,
    isHindi: Boolean,
    onCardClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val title = if (isHindi) listing.titleHi else listing.title
    val description = if (isHindi) listing.descriptionHi else listing.description
    val isExpired = listing.daysRemaining <= 0
    val isUrgent = listing.daysRemaining in 1..7

    val urgentBadgeBg = when {
        isExpired -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
        isUrgent -> LabhRoseUrgent
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val urgentBadgeTextColor = when {
        isExpired -> MaterialTheme.colorScheme.onErrorContainer
        isUrgent -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val bookmarkTint by animateColorAsState(
        targetValue = if (listing.isSaved) LabhAmber else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "bookmark_tint"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCardClick() }
            .testTag("listing_card_${listing.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Top badges row: Source tag, State tag, and Bookmark/Share buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    // Source Chip
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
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
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = listing.sourceName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // State Chip
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = listing.state,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Action icons: Bookmark & Share
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { shareListing(context, listing, isHindi) },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("share_button_${listing.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onBookmarkClick,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("bookmark_button_${listing.id}")
                    ) {
                        Icon(
                            imageVector = if (listing.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (listing.isSaved) "Remove bookmark" else "Save bookmark",
                            tint = bookmarkTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Title
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 1-2 lines description
            Text(
                text = description,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Footer Row: Last Date highlight badge & Education Level
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Deadline pill with red highlight if <= 7 days
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = urgentBadgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = urgentBadgeTextColor,
                            modifier = Modifier.size(14.dp)
                        )
                        val deadlineText = when {
                            isExpired -> if (isHindi) "समय समाप्त (Expired)" else "Expired"
                            isUrgent -> if (isHindi) "🚨 ${listing.daysRemaining} दिन शेष (${listing.deadlineDate})" else "🚨 ${listing.daysRemaining} days left (${listing.deadlineDate})"
                            else -> if (isHindi) "अंतिम तिथि: ${listing.deadlineDate}" else "Deadline: ${listing.deadlineDate}"
                        }
                        Text(
                            text = deadlineText,
                            fontSize = 12.sp,
                            fontWeight = if (isUrgent || isExpired) FontWeight.ExtraBold else FontWeight.Medium,
                            color = urgentBadgeTextColor
                        )
                    }
                }

                // Education Level tag
                Text(
                    text = listing.educationLevel,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun shareListing(context: Context, listing: ListingEntity, isHindi: Boolean) {
    val title = if (isHindi) listing.titleHi else listing.title
    val shareBody = buildString {
        append("📢 *Yuvapanel Alert*\n\n")
        append("*$title*\n")
        append("🏛️ Authority: ${listing.sourceName}\n")
        append("📍 State: ${listing.state}\n")
        append("⏳ Last Date: ${listing.deadlineDate} (${listing.daysRemaining} days remaining)\n")
        append("🔗 Official Portal: ${listing.officialLink}\n\n")
        append("Shared via Yuvapanel App - Get instant alerts on government schemes, exams & scholarships!")
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    context.startActivity(Intent.createChooser(intent, if (isHindi) "साझा करें" else "Share via"))
}
