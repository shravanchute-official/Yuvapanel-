package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * AdMob Configuration for Yuvapanel
 * Production IDs are injected at build time via BuildConfig from Secrets / .env.
 */
object AdMobConfig {
    val APP_ID: String
        get() = com.example.BuildConfig.ADMOB_APP_ID

    val BANNER_AD_UNIT_ID: String
        get() = com.example.BuildConfig.ADMOB_BANNER_AD_UNIT_ID

    val INTERSTITIAL_AD_UNIT_ID: String
        get() = com.example.BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID

    // Google AdMob standard test ad units (for safe local development)
    const val BANNER_TEST_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val INTERSTITIAL_TEST_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
}

/**
 * AdMob Interstitial Helper
 */
object AdMobManager {
    private const val TAG = "AdMobManager"
    const val MIN_DETAIL_EXITS_BEFORE_FIRST_AD = 2
    const val INTERSTITIAL_COOLDOWN_MS = 3 * 60 * 1000L // 3 minutes cooldown between interstitials
    private var interstitialAd: InterstitialAd? = null

    /**
     * Play Store Better Ads compliance gate:
     * Never show on the very first detail exit, and enforce a minimum 3-minute cooldown
     * between full-screen interstitial impressions.
     */
    fun shouldShowInterstitialOnExit(
        detailExitCount: Int,
        lastShownAtMillis: Long,
        nowMillis: Long
    ): Boolean {
        if (detailExitCount < MIN_DETAIL_EXITS_BEFORE_FIRST_AD) return false
        if (lastShownAtMillis <= 0L) return true
        return (nowMillis - lastShownAtMillis) >= INTERSTITIAL_COOLDOWN_MS
    }

    fun isEmulator(): Boolean {
        val model = (Build.MODEL ?: "").lowercase()
        val manufacturer = (Build.MANUFACTURER ?: "").lowercase()
        val hardware = (Build.HARDWARE ?: "").lowercase()
        val product = (Build.PRODUCT ?: "").lowercase()
        val fingerprint = (Build.FINGERPRINT ?: "").lowercase()
        val brand = (Build.BRAND ?: "").lowercase()
        val device = (Build.DEVICE ?: "").lowercase()

        return fingerprint.startsWith("generic")
                || fingerprint.startsWith("unknown")
                || fingerprint.contains("google/sdk")
                || fingerprint.contains("vbox")
                || model.contains("google_sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for x86")
                || model.contains("sdk")
                || model.contains("cuttlefish")
                || manufacturer.contains("genymotion")
                || (manufacturer.contains("google") && model.contains("sdk"))
                || hardware.contains("goldfish")
                || hardware.contains("ranchu")
                || hardware.contains("vbox86")
                || hardware.contains("cutf")
                || product.contains("sdk")
                || product.contains("google_sdk")
                || product.contains("emulator")
                || product.contains("simulator")
                || product.startsWith("cf_")
                || device.contains("vsoc")
                || device.contains("emu64")
                || (brand.startsWith("generic") && device.startsWith("generic"))
    }

    fun isInterstitialLoaded(): Boolean = interstitialAd != null

    fun loadInterstitial(context: Context, adUnitId: String = AdMobConfig.INTERSTITIAL_AD_UNIT_ID) {
        if (isEmulator()) {
            return
        }
        val targetAdUnitId = if (com.example.BuildConfig.DEBUG) {
            AdMobConfig.INTERSTITIAL_TEST_UNIT_ID
        } else {
            adUnitId.takeIf { it.isNotBlank() } ?: return
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            try {
                val adRequest = AdRequest.Builder().build()
                InterstitialAd.load(
                    context,
                    targetAdUnitId,
                    adRequest,
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            Log.d(TAG, "Interstitial ad loaded successfully")
                            interstitialAd = ad
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w(TAG, "Interstitial ad failed to load: code ${error.code}, message: ${error.message}")
                            interstitialAd = null
                        }
                    }
                )
            } catch (e: Exception) {
                Log.w(TAG, "Interstitial ad loading error", e)
                interstitialAd = null
            }
        }
    }

    fun showInterstitial(
        activity: Activity,
        onShown: () -> Unit = {},
        onDismissed: () -> Unit = {}
    ) {
        if (isEmulator()) {
            onDismissed()
            return
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val ad = interstitialAd
            if (ad != null) {
                try {
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() {
                            Log.d(TAG, "Interstitial showed full screen content")
                            onShown()
                        }

                        override fun onAdDismissedFullScreenContent() {
                            Log.d(TAG, "Interstitial dismissed")
                            interstitialAd = null
                            onDismissed()
                            loadInterstitial(activity)
                        }

                        override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                            Log.w(TAG, "Interstitial failed to show: ${error.message}")
                            interstitialAd = null
                            onDismissed()
                            loadInterstitial(activity)
                        }
                    }
                    ad.show(activity)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to show interstitial", e)
                    interstitialAd = null
                    onDismissed()
                    loadInterstitial(activity)
                }
            } else {
                onDismissed()
                loadInterstitial(activity)
            }
        }
    }
}

/**
 * Live Google AdMob Banner Composable.
 * Collapses cleanly (0dp height) on emulators, offline states, or failed loads—never renders fake fallback ads.
 */
@Composable
fun AdMobBannerView(
    modifier: Modifier = Modifier,
    adUnitId: String = AdMobConfig.BANNER_AD_UNIT_ID
) {
    val isEmulator = remember { AdMobManager.isEmulator() }
    val targetAdUnitId = if (com.example.BuildConfig.DEBUG) {
        AdMobConfig.BANNER_TEST_UNIT_ID
    } else {
        adUnitId
    }
    if (isEmulator || targetAdUnitId.isBlank()) {
        return
    }

    var isAdLoaded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isAdLoaded) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier)
            .testTag("ad_banner_footer"),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { context ->
                AdView(context).apply {
                    // Collapse until real AdMob fill succeeds so zero fake/empty banner gaps show
                    visibility = View.GONE
                    // Set software layer type to avoid Mesa OpenGL driver missing rendernode error on emulator
                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                    setAdSize(AdSize.BANNER)
                    this.adUnitId = targetAdUnitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            visibility = View.VISIBLE
                            isAdLoaded = true
                            Log.d("AdMobBanner", "Banner ad loaded successfully")
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            visibility = View.GONE
                            isAdLoaded = false
                            Log.w("AdMobBanner", "Banner ad failed to load: code ${error.code}, message: ${error.message}")
                        }
                    }
                    try {
                        loadAd(AdRequest.Builder().build())
                    } catch (e: Exception) {
                        visibility = View.GONE
                        isAdLoaded = false
                        Log.w("AdMobBanner", "Ad request error: ${e.message}")
                    }
                }
            },
            onRelease = { adView ->
                try {
                    adView.destroy()
                } catch (e: Exception) {
                    Log.w("AdMobBanner", "AdView destroy error", e)
                }
            }
        )
    }
}

/**
 * Footer Banner matching AdMob placement
 */
@Composable
fun AdBannerFooter(
    modifier: Modifier = Modifier
) {
    AdMobBannerView(modifier = modifier)
}
