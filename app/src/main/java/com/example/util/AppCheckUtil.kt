package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by Firebase SDK and AI Studio runtime harness
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

enum class AppCheckTokenSource {
    INTENT_EXTRA,
    DOT_ENV,
    SDK_AUTO_GENERATED,
    NOT_CONFIGURED,
    RELEASE_RECAPTCHA
}

data class AppCheckDiagnosticsState(
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val providerName: String = if (BuildConfig.DEBUG) "DebugAppCheckProvider" else "RecaptchaAppCheckProvider",
    val tokenSource: AppCheckTokenSource = if (BuildConfig.DEBUG) AppCheckTokenSource.NOT_CONFIGURED else AppCheckTokenSource.RELEASE_RECAPTCHA,
    val envTokenConfigured: Boolean = false,
    val storedDebugToken: String? = null,
    val maskedTokenPreview: String? = null,
    val isTestingToken: Boolean = false,
    val attestationSucceeded: Boolean? = null,
    val attestationStatus: String? = null
)

@Volatile
private var lastResolvedDebugSource: AppCheckTokenSource? = null

private fun isPlaceholderToken(token: String?): Boolean {
    if (token.isNullOrBlank()) return true
    val normalized = token.trim().lowercase()
    return normalized.startsWith("your-") ||
        normalized.startsWith("your_") ||
        normalized.contains("xxxxxxxx") ||
        normalized == "placeholder"
}

fun maskDebugToken(token: String?): String? {
    val clean = token?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return if (clean.length >= 16) {
        "${clean.take(8)}-••••-••••-${clean.takeLast(6)}"
    } else {
        "${clean.take(4)}••••"
    }
}

@SuppressLint("ApplySharedPref", "DiscouragedApi")
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        // 1. Ensure FirebaseApp is initialized
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            // 2. Debug: Check Intent extra first (runtime harness override), then local .env BuildConfig
            val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()?.takeIf { !isPlaceholderToken(it) }
            val envToken = BuildConfig.DEBUG_APP_CHECK_TOKEN.trim().takeIf { !isPlaceholderToken(it) }

            val resolvedToken = intentToken ?: envToken
            val source = when {
                intentToken != null -> AppCheckTokenSource.INTENT_EXTRA
                envToken != null -> AppCheckTokenSource.DOT_ENV
                else -> null
            }

            if (resolvedToken != null) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit required so DebugAppCheckProviderFactory reads it immediately
                prefs.edit(commit = true) {
                    putString(DEBUG_SECRET_KEY, resolvedToken)
                }
                lastResolvedDebugSource = source
                Log.d(TAG, "App Check debug secret configured from $source.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra or .env; SDK will use or generate local debug secret.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            // 3. Release: Look up recaptcha_site_key safely without throwing Resources.NotFoundException
            lastResolvedDebugSource = AppCheckTokenSource.RELEASE_RECAPTCHA
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun getAppCheckDiagnostics(context: Context): AppCheckDiagnosticsState {
    if (!BuildConfig.DEBUG) {
        return AppCheckDiagnosticsState(
            isDebugBuild = false,
            providerName = "RecaptchaAppCheckProvider",
            tokenSource = AppCheckTokenSource.RELEASE_RECAPTCHA,
            envTokenConfigured = false,
            storedDebugToken = null,
            maskedTokenPreview = null
        )
    }

    val envConfigured = !isPlaceholderToken(BuildConfig.DEBUG_APP_CHECK_TOKEN)
    val storedSecret = try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.trim()?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.w(TAG, "Unable to read App Check debug store: ${e.message}")
        null
    }

    val resolvedSource = when {
        lastResolvedDebugSource == AppCheckTokenSource.INTENT_EXTRA -> AppCheckTokenSource.INTENT_EXTRA
        envConfigured && storedSecret == BuildConfig.DEBUG_APP_CHECK_TOKEN.trim() -> AppCheckTokenSource.DOT_ENV
        envConfigured -> AppCheckTokenSource.DOT_ENV
        !storedSecret.isNullOrBlank() -> AppCheckTokenSource.SDK_AUTO_GENERATED
        else -> AppCheckTokenSource.NOT_CONFIGURED
    }

    val effectiveDebugToken = storedSecret ?: BuildConfig.DEBUG_APP_CHECK_TOKEN.trim().takeIf { envConfigured }

    return AppCheckDiagnosticsState(
        isDebugBuild = true,
        providerName = "DebugAppCheckProvider",
        tokenSource = resolvedSource,
        envTokenConfigured = envConfigured,
        storedDebugToken = effectiveDebugToken,
        maskedTokenPreview = maskDebugToken(effectiveDebugToken)
    )
}

fun testLiveAppCheckToken(context: Context, onResult: (Boolean, String) -> Unit) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnSuccessListener { tokenResponse ->
                val valid = !tokenResponse.token.isNullOrBlank()
                if (valid) {
                    onResult(true, "App Check attestation token issued successfully.")
                } else {
                    onResult(false, "App Check returned an empty token.")
                }
            }
            .addOnFailureListener { error ->
                onResult(false, error.localizedMessage ?: "App Check exchange failed. Verify your debug token in Firebase Console.")
            }
    } catch (e: Exception) {
        onResult(false, e.localizedMessage ?: "Failed to invoke FirebaseAppCheck.")
    }
}
