package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.LabhXViewModel
import com.example.ui.theme.YuvapanelAmber
import com.example.ui.theme.YuvapanelBlueActive
import com.example.ui.theme.YuvapanelEmeraldSuccess
import com.example.ui.theme.YuvapanelNavy
import com.example.ui.theme.YuvapanelRoseUrgent
import com.example.util.AppCheckTokenSource
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeveloperAppCheckGuideScreen(
    viewModel: LabhXViewModel,
    isHindi: Boolean,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val diagnostics by viewModel.appCheckDiagnostics.collectAsState()
    var revealFullToken by remember { mutableStateOf(false) }
    var lastCopiedTag by remember { mutableStateOf<String?>(null) }
    var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }

    LaunchedEffect(Unit) {
        viewModel.refreshAppCheckDiagnostics()
    }

    LaunchedEffect(lastCopiedTag) {
        if (lastCopiedTag != null) {
            delay(1800)
            lastCopiedTag = null
        }
    }

    fun copyToClipboard(tag: String, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        lastCopiedTag = tag
        val msg = if (isHindi) "$label कॉपी हो गया!" else "$label copied!"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isHindi) "App Check डिबग गाइड" else "App Check Debug Guide",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isHindi) "डेवलपर .env और टेस्टिंग सेटअप" else "Developer .env & Testing Setup",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dev_guide_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isHindi) "वापस जाएं" else "Navigate back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshAppCheckDiagnostics() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_appcheck_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = if (isHindi) "स्थिति रीफ़्रेश करें" else "Refresh diagnostics",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Header Banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        YuvapanelNavy,
                                        Color(0xFF1E3A8A),
                                        YuvapanelBlueActive
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Terminal,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .size(20.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = YuvapanelEmeraldSuccess.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "FIREBASE_APPCHECK_DEBUG_TOKEN",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFA7F3D0),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isHindi)
                                    "लोकल टेस्टिंग के लिए App Check डिबग टोकन सेटअप"
                                else
                                    "Set Up App Check Debug Tokens for Local Testing",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (isHindi)
                                    "रीइंस्टॉल के बाद भी डिबग बिल्ड में Firebase अनुमतियाँ चालू रखने के लिए अपना डिबग UUID जनरेट करें, Firebase Console में जोड़ें और लोकल .env में सेव करें।"
                                else
                                    "Generate your debug UUID, register it in Firebase Console, and store it in your gitignored .env file so debug builds stay attested across reinstalls.",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                // Live App Check Environment Diagnostics Card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                            .testTag("appcheck_live_status_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isHindi) "लाइव App Check स्थिति" else "Live App Check Status",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                StatusPill(
                                    text = if (diagnostics.isDebugBuild) "DEBUG" else "RELEASE",
                                    backgroundColor = if (diagnostics.isDebugBuild)
                                        YuvapanelEmeraldSuccess.copy(alpha = 0.14f)
                                    else
                                        YuvapanelAmber.copy(alpha = 0.16f),
                                    contentColor = if (diagnostics.isDebugBuild)
                                        Color(0xFF047857)
                                    else
                                        Color(0xFFB45309)
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            DiagnosticKeyValueRow(
                                label = if (isHindi) "सक्रिय प्रोवाइडर" else "Active Provider",
                                value = diagnostics.providerName
                            )

                            val sourceLabel = when (diagnostics.tokenSource) {
                                AppCheckTokenSource.DOT_ENV ->
                                    if (isHindi) ".env (BuildConfig) से लोड" else "Loaded from .env"
                                AppCheckTokenSource.INTENT_EXTRA ->
                                    if (isHindi) "Runtime Intent Extra से लोड" else "Runtime Intent Extra"
                                AppCheckTokenSource.SDK_AUTO_GENERATED ->
                                    if (isHindi) "SDK द्वारा स्थानीय रूप से जनरेटेड" else "SDK Auto-Generated (Local)"
                                AppCheckTokenSource.NOT_CONFIGURED ->
                                    if (isHindi) "अभी सेट नहीं (नीचे सत्यापित करें)" else "Not Set Yet (Test or Check Logcat)"
                                AppCheckTokenSource.RELEASE_RECAPTCHA ->
                                    if (isHindi) "Release Mode (डिबग टोकन बंद)" else "Release Mode (Debug Disabled)"
                            }

                            DiagnosticKeyValueRow(
                                label = if (isHindi) "टोकन स्रोत" else "Token Source",
                                value = sourceLabel
                            )

                            if (diagnostics.isDebugBuild) {
                                val storedToken = diagnostics.storedDebugToken
                                if (!storedToken.isNullOrBlank()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isHindi) "सक्रिय डिबग टोकन" else "Active Debug Secret",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            IconButton(
                                                onClick = { revealFullToken = !revealFullToken },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("toggle_reveal_token_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (revealFullToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (revealFullToken) {
                                                        if (isHindi) "टोकन छिपाएं" else "Hide token"
                                                    } else {
                                                        if (isHindi) "टोकन दिखाएं" else "Show token"
                                                    },
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (revealFullToken) storedToken else (diagnostics.maskedTokenPreview ?: ""),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    copyToClipboard(
                                                        tag = "active_uuid",
                                                        label = "Debug UUID",
                                                        text = storedToken
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("copy_active_token_uuid_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (lastCopiedTag == "active_uuid") Icons.Default.Check else Icons.Default.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isHindi) "UUID कॉपी" else "Copy UUID",
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    copyToClipboard(
                                                        tag = "active_env",
                                                        label = ".env entry",
                                                        text = "FIREBASE_APPCHECK_DEBUG_TOKEN=$storedToken"
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("copy_active_token_env_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (lastCopiedTag == "active_env") Icons.Default.Check else Icons.Default.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isHindi) ".env लाइन कॉपी" else "Copy .env Line",
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = YuvapanelAmber.copy(alpha = 0.12f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = Color(0xFFD97706),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (isHindi)
                                                    "अभी कोई डिबग टोकन सेव नहीं मिला। नीचे 'Firebase से सत्यापित करें' दबाएं या Logcat देखें।"
                                                else
                                                    "No debug secret cached yet. Tap 'Verify with Firebase' below to initialize one or inspect Logcat.",
                                                fontSize = 12.sp,
                                                lineHeight = 17.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.runLiveAppCheckVerification() },
                                enabled = !diagnostics.isTestingToken,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("verify_appcheck_token_button")
                            ) {
                                if (diagnostics.isTestingToken) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (isHindi) "सत्यापित हो रहा है..." else "Verifying...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.BugReport,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHindi) "Firebase से सत्यापित करें (Generate / Test)" else "Verify with Firebase (Generate / Test)",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            diagnostics.attestationStatus?.let { statusText ->
                                val ok = diagnostics.attestationSucceeded == true
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (ok) YuvapanelEmeraldSuccess.copy(alpha = 0.12f) else YuvapanelRoseUrgent.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = if (ok) Color(0xFF047857) else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Section Title for Steps
                item {
                    Text(
                        text = if (isHindi) "चरण-दर-चरण सेटअप गाइड" else "Step-by-Step Setup Walkthrough",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Step 1
                item {
                    GuideStepCard(
                        stepNumber = "1",
                        title = if (isHindi) "Debug टोकन जनरेट करें" else "Generate a Debug Token",
                        description = if (isHindi)
                            "डिबग बिल्ड चलाएं और Logcat में DebugAppCheckProvider फ़िल्टर करें। पहली बार चलने पर SDK एक UUID प्रिंट करता है (या ऊपर 'Verify with Firebase' बटन दबाकर तुरंत जनरेट करें)।"
                        else
                            "Run a debug build and filter Logcat for DebugAppCheckProvider. On first run, the SDK prints a UUID (or tap 'Verify with Firebase' above to trigger & inspect it locally).",
                        codeSnippet = "adb logcat -s DebugAppCheckProvider",
                        isCopied = lastCopiedTag == "step1_logcat",
                        copyButtonTestTag = "copy_logcat_cmd_button",
                        isHindi = isHindi,
                        onCopy = {
                            copyToClipboard(
                                tag = "step1_logcat",
                                label = "Logcat command",
                                text = "adb logcat -s DebugAppCheckProvider"
                            )
                        }
                    )
                }

                // Step 2
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StepCardHeader(
                                stepNumber = "2",
                                title = if (isHindi) "Firebase Console में टोकन रजिस्टर करें" else "Register Token in Firebase Console"
                            )
                            Text(
                                text = if (isHindi)
                                    "प्रोजेक्ट yuvapanel-31bc5 (com.yuvapanel.app) के लिए नीचे दिए गए पथ पर जाकर अपना UUID जोड़ें:"
                                else
                                    "Add your UUID to the App Check allowlist for project yuvapanel-31bc5 (com.yuvapanel.app):",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Firebase Console",
                                    "App Check",
                                    "Apps",
                                    "⋮ Manage debug tokens",
                                    "Add debug token"
                                ).forEach { breadcrumb ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = breadcrumb,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Step 3
                item {
                    GuideStepCard(
                        stepNumber = "3",
                        title = if (isHindi) "लोकल .env फ़ाइल में टोकन सेव करें" else "Set FIREBASE_APPCHECK_DEBUG_TOKEN in .env",
                        description = if (isHindi)
                            "प्रोजेक्ट रूट में स्थित अपनी लोकल .env फ़ाइल में यह लाइन जोड़ें। .env पहले से .gitignore में है, इसलिए आपका टोकन Git में नहीं जाएगा।"
                        else
                            "Add this line to your local gitignored .env file at the project root so every debug build injects it automatically without editing source code.",
                        codeSnippet = "FIREBASE_APPCHECK_DEBUG_TOKEN=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
                        isCopied = lastCopiedTag == "step3_env",
                        copyButtonTestTag = "copy_env_template_button",
                        isHindi = isHindi,
                        onCopy = {
                            copyToClipboard(
                                tag = "step3_env",
                                label = ".env template",
                                text = "FIREBASE_APPCHECK_DEBUG_TOKEN=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
                            )
                        },
                        footerNote = if (isHindi)
                            "सुरक्षा नियम: असली टोकन कभी .env.example या local.properties में न डालें। यह मान केवल Debug बिल्ड में उपयोग होता है और Release APK से पूरी तरह हटा दिया जाता है।"
                        else
                            "Security Note: Never commit real tokens into .env.example or add them to local.properties. Gradle injects this value into debug builds only and strips it from release APKs."
                    )
                }

                // Step 4
                item {
                    GuideStepCard(
                        stepNumber = "4",
                        title = if (isHindi) "रीबिल्ड करें और पुनः जांचें" else "Rebuild Debug APK & Verify",
                        description = if (isHindi)
                            ".env अपडेट करने के बाद ऐप को Debug मोड में रीबिल्ड करें और ऊपर 'Firebase से सत्यापित करें' पर टैप करें। अब रीइंस्टॉल पर भी वही टोकन रहेगा।"
                        else
                            "After updating .env, rebuild the debug APK (or run in Android Studio) and return here to tap 'Verify with Firebase'. Your token source will now show 'Loaded from .env'.",
                        codeSnippet = "gradle :app:assembleDebug",
                        isCopied = lastCopiedTag == "step4_gradle",
                        copyButtonTestTag = "copy_gradle_cmd_button",
                        isHindi = isHindi,
                        onCopy = {
                            copyToClipboard(
                                tag = "step4_gradle",
                                label = "Gradle debug command",
                                text = "gradle :app:assembleDebug"
                            )
                        }
                    )
                }

                // Troubleshooting Accordion
                item {
                    val faqs = if (isHindi) {
                        listOf(
                            "Firestore में PERMISSION_DENIED या 403 त्रुटि क्यों आती है?" to
                                "या तो App Check लागू है और आपका वर्तमान डिबग UUID Firebase Console में दर्ज नहीं है, या लाइव डेटाबेस पर firestore.rules प्रकाशित नहीं हुए हैं। अपना UUID कॉपी करके Firebase Console → App Check → Manage debug tokens में जोड़ें।",
                            "ऐप रीइंस्टॉल करने पर नया डिबग टोकन क्यों बन जाता है?" to
                                "बिना .env के SDK ऐप के स्थानीय SharedPreferences में एक नया UUID बनाता है जो ऐप अनइंस्टॉल करने पर मिट जाता है। .env में FIREBASE_APPCHECK_DEBUG_TOKEN सेट करने से हर डिबग बिल्ड में वही पंजीकृत टोकन लोड होता है।",
                            "क्या यह टोकन Release APK में भी काम करेगा?" to
                                "नहीं। सुरक्षा के लिए Release बिल्ड इस .env मान को पूरी तरह अनदेखा करता है और उत्पादन सत्यापन (reCAPTCHA / Play Integrity) का उपयोग करता है।"
                        )
                    } else {
                        listOf(
                            "Why do I see PERMISSION_DENIED or HTTP 403 errors?" to
                                "Either App Check enforcement is active and your current debug UUID isn't listed in Firebase Console, or firestore.rules haven't been published to the active database. Copy your active UUID above and add it under App Check → Manage debug tokens.",
                            "Why does my debug token change after reinstalling the app?" to
                                "Without FIREBASE_APPCHECK_DEBUG_TOKEN in .env, the SDK generates a random UUID inside app-private storage that disappears when you uninstall. Setting it in .env pins the exact allowlisted UUID across reinstalls.",
                            "Will this token be bundled into Release builds?" to
                                "No. Release builds strictly emit an empty value and use the production App Check provider, ensuring debug secrets never ship to users."
                        )
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isHindi) "सामान्य समस्याएं व समाधान" else "Troubleshooting FAQ",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            faqs.forEachIndexed { index, (question, answer) ->
                                val expanded = expandedFaqIndex == index
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("troubleshoot_accordion_$index")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                expandedFaqIndex = if (expanded) null else index
                                            }
                                            .padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = question,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (expanded) "Collapse" else "Expand",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    AnimatedVisibility(visible = expanded) {
                                        Text(
                                            text = answer,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                    }
                                    if (index < faqs.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepCardHeader(
    stepNumber: String,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun GuideStepCard(
    stepNumber: String,
    title: String,
    description: String,
    codeSnippet: String,
    isCopied: Boolean,
    copyButtonTestTag: String,
    isHindi: Boolean,
    onCopy: () -> Unit,
    footerNote: String? = null
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StepCardHeader(stepNumber = stepNumber, title = title)
            Text(
                text = description,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Monospace terminal/env snippet box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(YuvapanelNavy)
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = codeSnippet,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color(0xFFE2E8F0),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                )
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(copyButtonTestTag)
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                        contentDescription = if (isHindi) "कोड कॉपी करें" else "Copy snippet",
                        tint = if (isCopied) YuvapanelEmeraldSuccess else Color(0xFF93C5FD),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (!footerNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = footerNote,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticKeyValueRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = backgroundColor
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
