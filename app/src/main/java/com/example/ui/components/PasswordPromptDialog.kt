package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.LabhBlueActive
import com.example.ui.theme.LabhRoseUrgent
import kotlinx.coroutines.delay

private const val ADMIN_LOCKOUT_DURATION_MS = 5 * 60 * 60 * 1000L // 5 Hours in milliseconds (18,000,000 ms)
private const val MAX_FAILED_ATTEMPTS = 2
private const val PREFS_NAME = "yuvapanel_admin_pin_security"
private const val KEY_FAILED_ATTEMPTS = "admin_failed_attempts"
private const val KEY_LOCKOUT_UNTIL = "admin_lockout_until"

// One-way SHA-256 hash injected from Secrets / .env via BuildConfig
private val DEFAULT_PIN_SHA256: String
    get() = com.example.BuildConfig.ADMIN_PIN_SHA256

private fun hashPinSha256(input: String): String {
    val md = java.security.MessageDigest.getInstance("SHA-256")
    val digest = md.digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

/**
 * Security PIN dialog for Admin CMS Panel.
 *
 * Security Policy:
 * - Uses one-way SHA-256 hash comparison so raw PIN is never stored in plaintext inside the APK.
 * - Allows a maximum of 2 failed attempts.
 * - After 2 incorrect PIN attempts, triggers an enforced 5-hour lockout.
 * - State is persistently stored in SharedPreferences to prevent bypass upon app restart.
 * - Displays a live countdown timer during lockout.
 */
@Composable
fun PasswordPromptDialog(
    targetName: String,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit,
    requiredPasswordHash: String = DEFAULT_PIN_SHA256
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var enteredPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    var failedAttempts by remember {
        mutableIntStateOf(prefs.getInt(KEY_FAILED_ATTEMPTS, 0))
    }
    var lockoutUntilMillis by remember {
        mutableLongStateOf(prefs.getLong(KEY_LOCKOUT_UNTIL, 0L))
    }
    var remainingSeconds by remember {
        mutableLongStateOf(0L)
    }

    val isLockedOut = lockoutUntilMillis > System.currentTimeMillis()

    // Live countdown ticker during the 5-hour lockout
    LaunchedEffect(lockoutUntilMillis) {
        while (true) {
            val now = System.currentTimeMillis()
            val diffMs = lockoutUntilMillis - now
            if (diffMs > 0) {
                remainingSeconds = (diffMs + 999) / 1000
            } else {
                remainingSeconds = 0
                if (lockoutUntilMillis > 0) {
                    // Lockout period expired: reset attempts
                    prefs.edit {
                        putInt(KEY_FAILED_ATTEMPTS, 0)
                        putLong(KEY_LOCKOUT_UNTIL, 0L)
                    }
                    failedAttempts = 0
                    lockoutUntilMillis = 0L
                    errorMessage = null
                }
            }
            delay(1000L)
        }
    }

    LaunchedEffect(isLockedOut) {
        if (!isLockedOut) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    fun formatRemainingTime(totalSec: Long): String {
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return if (isHindi) {
            "${hours} घंटे ${minutes} मिनट ${seconds} सेकंड"
        } else {
            "${hours}h ${minutes}m ${seconds}s"
        }
    }

    fun submitPin() {
        if (isLockedOut) return

        if (requiredPasswordHash.isNotBlank() && hashPinSha256(enteredPassword.trim()) == requiredPasswordHash) {
            // Correct PIN: Reset security counters and allow access
            prefs.edit {
                putInt(KEY_FAILED_ATTEMPTS, 0)
                putLong(KEY_LOCKOUT_UNTIL, 0L)
            }
            failedAttempts = 0
            lockoutUntilMillis = 0L
            errorMessage = null
            onSuccess()
        } else {
            val newAttempts = failedAttempts + 1
            failedAttempts = newAttempts
            enteredPassword = ""

            if (newAttempts >= MAX_FAILED_ATTEMPTS) {
                // 2 failed attempts reached -> Enforce 5 Hours Lockout
                val lockoutTime = System.currentTimeMillis() + ADMIN_LOCKOUT_DURATION_MS
                lockoutUntilMillis = lockoutTime
                prefs.edit {
                    putInt(KEY_FAILED_ATTEMPTS, newAttempts)
                    putLong(KEY_LOCKOUT_UNTIL, lockoutTime)
                }
                errorMessage = null
            } else {
                prefs.edit { putInt(KEY_FAILED_ATTEMPTS, newAttempts) }
                val attemptsLeft = MAX_FAILED_ATTEMPTS - newAttempts
                errorMessage = if (isHindi) {
                    "गलत पिन! केवल $attemptsLeft प्रयास शेष है। 2 गलत प्रयासों पर 5 घंटे का लॉकआउट लगेगा।"
                } else {
                    "Incorrect PIN! Only $attemptsLeft attempt remaining before 5-hour security lockout."
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("password_lock_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Lock Icon (Red for Lockout, Blue for Normal)
                Surface(
                    shape = CircleShape,
                    color = if (isLockedOut) Color(0xFFFEF2F2) else Color(0xFFEFF6FF),
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isLockedOut) Icons.Default.LockClock else Icons.Default.Lock,
                            contentDescription = "Secured",
                            tint = if (isLockedOut) LabhRoseUrgent else LabhBlueActive,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (isLockedOut) {
                        if (isHindi) "सुरक्षा लॉकआउट (5 घंटे)" else "Security Lockout (5 Hours)"
                    } else {
                        if (isHindi) "$targetName लॉक है" else "$targetName is Locked"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLockedOut) LabhRoseUrgent else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (isLockedOut) {
                    // 5-Hour Lockout Active Banner & Countdown
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .testTag("admin_lockout_warning")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isHindi)
                                    "🚨 2 गलत प्रयासों के कारण एडमिन सीएमएस 5 घंटे के लिए लॉक कर दिया गया है।"
                                else
                                    "🚨 Admin CMS locked for 5 hours due to 2 failed password attempts.",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF991B1B),
                                textAlign = TextAlign.Center,
                                lineHeight = 17.sp
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HourglassBottom,
                                        contentDescription = null,
                                        tint = LabhRoseUrgent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = formatRemainingTime(remainingSeconds),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LabhRoseUrgent
                                    )
                                }
                            }

                            Text(
                                text = if (isHindi) "कृपया समय समाप्त होने के बाद ही पुनः प्रयास करें।" else "Please wait until the countdown ends before trying again.",
                                fontSize = 11.sp,
                                color = Color(0xFF7F1D1D),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (isHindi)
                            "कृपया आगे बढ़ने के लिए 6-अंकीय एडमिन पिन दर्ज करें"
                        else
                            "Enter the 6-digit access PIN to unlock Admin CMS",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // 1 Attempt remaining warning badge
                    if (failedAttempts == 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFFBEB)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isHindi) "⚠️ 1 गलत प्रयास दर्ज! 1 और गलत प्रयास पर 5 घंटे का लॉकआउट लगेगा।" else "⚠️ 1 failed attempt! 1 more will lock out for 5 hours.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = enteredPassword,
                        onValueChange = {
                            if (it.length <= 10) {
                                enteredPassword = it
                                errorMessage = null
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("password_lock_input"),
                        placeholder = {
                            Text(
                                text = if (isHindi) "एडमिन पिन दर्ज करें" else "Enter Admin PIN",
                                fontSize = 14.sp
                            )
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        keyboardActions = KeyboardActions(
                            onDone = { submitPin() }
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        isError = errorMessage != null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LabhBlueActive,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage!!,
                            color = LabhRoseUrgent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_error_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("password_cancel_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isHindi) "बंद करें" else "Close",
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = { submitPin() },
                        enabled = !isLockedOut && enteredPassword.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("password_submit_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LabhBlueActive)
                    ) {
                        Text(
                            text = if (isHindi) "अनलॉक करें" else "Unlock",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
