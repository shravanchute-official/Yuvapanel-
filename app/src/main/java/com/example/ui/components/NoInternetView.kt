package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalWifiBad
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.util.NetworkStatus

/**
 * Full-screen or Container No Internet / Slow Internet View.
 * Displays the bundled offline image resource R.drawable.img_no_internet directly,
 * guaranteeing it renders even with 0 bytes of network connectivity.
 */
@Composable
fun NoInternetView(
    modifier: Modifier = Modifier,
    isHindi: Boolean = true,
    isSlowConnection: Boolean = false,
    isRetrying: Boolean = false,
    onRetry: () -> Unit,
    onViewSavedOffline: (() -> Unit)? = null,
    onDismissOrContinueOffline: (() -> Unit)? = null
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("no_internet_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Dismiss/Close button if user wants to browse cached screens
            if (onDismissOrContinueOffline != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = onDismissOrContinueOffline,
                        modifier = Modifier.testTag("close_no_internet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.Gray
                        )
                    }
                }
            }

            // Slow Connection Alert Pill (if internet is slow/unstable)
            if (isSlowConnection) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SignalWifiBad,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isHindi) "इंटरनेट की गति बहुत धीमी है" else "Slow Internet Connection",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E)
                        )
                    }
                }
            }

            // Local Bundled Image (Works 100% offline without any internet connection)
            Image(
                painter = painterResource(id = R.drawable.img_no_internet),
                contentDescription = if (isHindi) "इंटरनेट कनेक्शन उपलब्ध नहीं है" else "No Internet Connection",
                modifier = Modifier
                    .size(290.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .testTag("no_internet_illustration_image"),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Action Buttons
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Primary Retry Button
                Button(
                    onClick = onRetry,
                    enabled = !isRetrying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("no_internet_retry_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB)
                    )
                ) {
                    if (isRetrying) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.widthIn(8.dp))
                        Text(
                            text = if (isHindi) "कनेक्शन जांच रहे हैं..." else "Checking connection...",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.widthIn(8.dp))
                        Text(
                            text = if (isHindi) "फिर से कोशिश करें" else "Try Again",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // Secondary Button: Open Bookmarked / Saved Items Offline
                if (onViewSavedOffline != null) {
                    OutlinedButton(
                        onClick = onViewSavedOffline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("view_saved_offline_button"),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.widthIn(8.dp))
                        Text(
                            text = if (isHindi) "सहेजे गए लेख ऑफलाइन देखें" else "View Saved Items Offline",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Tertiary link to continue viewing cached data
                if (onDismissOrContinueOffline != null) {
                    Text(
                        text = if (isHindi) "कैश डेटा के साथ ऑफलाइन जारी रखें →" else "Continue offline with cached data →",
                        fontSize = 12.sp,
                        color = Color(0xFF4B5563),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clickable { onDismissOrContinueOffline() }
                            .testTag("continue_offline_link")
                    )
                }
            }
        }
    }
}

/**
 * Top Sticky Offline / Slow Network Status Banner.
 * Appears seamlessly at the top of screens when network is slow or lost,
 * without blocking cached read operations.
 */
@Composable
fun OfflineStatusBar(
    networkStatus: NetworkStatus,
    isHindi: Boolean = true,
    onRetryClick: () -> Unit,
    onOpenFullView: () -> Unit
) {
    AnimatedVisibility(
        visible = networkStatus != NetworkStatus.AVAILABLE,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val isSlow = networkStatus == NetworkStatus.SLOW
        val bgColor = if (isSlow) Color(0xFFFFFBEB) else Color(0xFFFEF2F2)
        val contentColor = if (isSlow) Color(0xFF92400E) else Color(0xFF991B1B)
        val icon = if (isSlow) Icons.Default.SignalWifiBad else Icons.Default.WifiOff

        val title = if (isSlow) {
            if (isHindi) "धीमा इंटरनेट कनेक्शन" else "Slow Internet Connection"
        } else {
            if (isHindi) "इंटरनेट कनेक्शन नहीं है (ऑफलाइन मोड)" else "No Internet Connection (Offline Mode)"
        }

        Surface(
            color = bgColor,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenFullView() }
                .testTag("offline_status_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = contentColor
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isHindi) "विवरण देखें" else "Details",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        modifier = Modifier.clickable { onOpenFullView() }
                    )
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Retry",
                        tint = contentColor,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onRetryClick() }
                    )
                }
            }
        }
    }
}
