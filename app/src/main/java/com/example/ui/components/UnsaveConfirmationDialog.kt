package com.example.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ListingEntity
import com.example.ui.theme.LabhRoseUrgent
import com.example.ui.util.Strings

@Composable
fun UnsaveConfirmationDialog(
    listing: ListingEntity,
    isHindi: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val title = if (isHindi) listing.titleHi else listing.title

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("unsave_confirmation_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Default.BookmarkRemove,
                contentDescription = null,
                tint = LabhRoseUrgent
            )
        },
        title = {
            Text(
                text = Strings.get("unsave_confirm_title", isHindi),
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                text = if (isHindi)
                    "क्या आप \"$title\" को अपनी सहेजी गई सूची से हटाना चाहते हैं?"
                else
                    "Do you want to remove \"$title\" from your bookmarks?",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = LabhRoseUrgent),
                modifier = Modifier.testTag("confirm_unsave_button")
            ) {
                Text(text = Strings.get("remove", isHindi))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_unsave_button")
            ) {
                Text(text = Strings.get("cancel", isHindi))
            }
        }
    )
}
