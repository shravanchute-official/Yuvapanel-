package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    isHindi: Boolean,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onBackClick()
    }

    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isHindi) "गोपनीयता नीति (Privacy Policy)" else "Privacy Policy",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isHindi) "अंतिम अपडेट: नवंबर 2026 • संस्करण 1.1" else "Last updated: November 2026 • Version 1.1",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("privacy_policy_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isHindi) "पीछे जाएं" else "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Trust Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_policy_hero_banner")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isHindi) "आपकी गोपनीयता हमारी सर्वोच्च प्राथमिकता है" else "Your Privacy Is Our Priority",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isHindi) "Yuvapanel कभी भी आपका व्यक्तिगत डेटा किसी तीसरे पक्ष को नहीं बेचता या किराए पर नहीं देता।" else "Yuvapanel never sells or rents your personal information to third parties.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // 1. Introduction
            PolicyCard(
                icon = Icons.Default.Policy,
                title = if (isHindi) "1. परिचय एवं दायरा" else "1. Introduction & Scope",
                content = if (isHindi) {
                    "Yuvapanel (पैकेज: com.yuvapanel.app) भारतीय छात्रों और युवाओं के लिए सार्वजनिक पोर्टलों से छात्रवृत्ति (Scholarships), सरकारी योजनाएं (Govt Schemes), और प्रतियोगी परीक्षाओं (Competitive Exams) की जानकारी संकलित करने वाला एक स्वतंत्र मंच है। यह गोपनीयता नीति बताती है कि ऐप का उपयोग करते समय हम कौन-सी जानकारी एकत्र करते हैं, उसका उपयोग कैसे होता है, और आप अपना डेटा कैसे हटा सकते हैं।"
                } else {
                    "Yuvapanel (Package ID: com.yuvapanel.app) is an independent student discovery portal that aggregates publicly available information about Indian scholarships, welfare schemes, and competitive exams. This Privacy Policy explains what data is collected, how it is processed, which third-party SDKs are used, and how you can control or delete your data."
                }
            )

            // 2. Information We Collect & App Permissions
            PolicyCard(
                icon = Icons.Default.Storage,
                title = if (isHindi) "2. एकत्र की जाने वाली जानकारी और अनुमतियाँ" else "2. Information We Collect & Permissions",
                content = if (isHindi) {
                    "• स्थानीय प्रोफाइल व पात्रता फ़िल्टर: राज्य, शिक्षा स्तर, श्रेणी, लिंग, भाषा वरीयता और वैकल्पिक नाम/मोबाइल नंबर केवल आपके डिवाइस पर (Android Room Database) सेव रहते हैं।\n• बुकमार्क और खोज इतिहास: सहेजी गई योजनाएं, डेडलाइन रिमाइंडर सेटिंग्स और हालिया खोजें आपके डिवाइस पर स्थानीय रूप से रहती हैं।\n• पुश नोटिफिकेशन (FCM व POST_NOTIFICATIONS): आपकी चुनी हुई श्रेणियों और डेडलाइन के अनुसार अलर्ट भेजने के लिए Firebase Cloud Messaging (FCM) रजिस्ट्रेशन टोकन व विषय प्राथमिकताएं उपयोग होती हैं। Android 13+ पर सूचना अनुमति वैकल्पिक है।\n• बैकग्राउंड सिंक (WorkManager): बंद या बैकग्राउंड ऐप में नए अपडेट और हटाई गई लिस्टिंग सिंक रखने के लिए हर 15 मिनट में ऑटो-सिंक चलता है।\n• एडमिन Google Sign-In: Google साइन-इन केवल अधिकृत एडमिन CMS पैनल सत्यापन के लिए सीमित है; सामान्य छात्रों को साइन-इन की आवश्यकता नहीं है।"
                } else {
                    "• Local Profile & Eligibility Preferences: Your selected State, Education Level, Reservation Category, Gender, preferred Language, and optional display name/phone are stored locally on your device (via Android Room Database).\n• Bookmarks & Search History: Saved opportunities, reminder schedules, and recent searches are stored locally on your device.\n• Push Notifications (FCM & POST_NOTIFICATIONS): A Firebase Cloud Messaging (FCM) registration token and topic subscriptions are used solely to deliver category, state, education-tier, and deadline alerts. Notification permission on Android 13+ is optional and manageable in Alerts -> Settings.\n• Background Sync (WorkManager): Periodic 15-minute sync runs when connected to keep listings and deletions up to date.\n• Admin-Only Google Sign-In: Google Sign-In is strictly restricted to authorized Admin CMS verification; students can use all discovery features without Google Sign-In."
                }
            )

            // 3. Government Disclaimer & External Portals
            PolicyCard(
                icon = Icons.Default.AccountBalance,
                title = if (isHindi) "3. सरकारी गैर-संबद्धता व बाहरी पोर्टल लिंक" else "3. Government Non-Affiliation & External Links",
                content = if (isHindi) {
                    "Yuvapanel किसी भी केंद्र या राज्य सरकार, मंत्रालय, विभाग या सरकारी परीक्षा एजेंसी से संबद्ध नहीं है और न ही किसी सरकारी संस्था का प्रतिनिधित्व करता है।\n\nऐप में दिखाई गई सभी जानकारी केवल सार्वजनिक रूप से उपलब्ध आधिकारिक सरकारी पोर्टलों (जैसे myscheme.gov.in, scholarships.gov.in, upsc.gov.in, ssc.gov.in, peb.mp.gov.in, mahadbt.maharashtra.gov.in) से 'Official Source Reference' के रूप में संकलित की जाती है। जब आप किसी आधिकारिक वेबसाइट लिंक को खोलते हैं, तो आप ऐप से बाहर संबंधित पोर्टल पर जाते हैं जहाँ उस वेबसाइट की अपनी गोपनीयता नीति लागू होती है।"
                } else {
                    "Yuvapanel is NOT an official government application and is NOT affiliated with, endorsed by, or representing any central or state government department, ministry, or examination authority.\n\nAll scheme, scholarship, and exam details are compiled strictly as an Official Source Reference from public portals (such as myscheme.gov.in, scholarships.gov.in, upsc.gov.in, ssc.gov.in, peb.mp.gov.in, mahadbt.maharashtra.gov.in). Tapping an official link opens the external website in your browser, which is governed by that portal's own privacy policy."
                },
                accentColor = Color(0xFFD97706)
            )

            // 4. Third-Party Services & Cloud Infrastructure
            PolicyCard(
                icon = Icons.Default.CloudDone,
                title = if (isHindi) "4. क्लाउड सिंक व थर्ड-पार्टी सेवाएँ (Firebase)" else "4. Third-Party Services & Cloud Sync (Firebase)",
                content = if (isHindi) {
                    "ऐप की विश्वसनीयता व सुरक्षा के लिए हम निम्नलिखित सेवाओं का उपयोग करते हैं:\n• Cloud Firestore: नई व अपडेट की गई सार्वजनिक लिस्टिंग और ब्रॉडकास्ट अलर्ट को सभी डिवाइस तक पहुँचाने के लिए।\n• Firebase Cloud Messaging (FCM): आपकी पसंद के अनुसार पुश नोटिफिकेशन और FCM टोकन डायग्नोस्टिक्स के लिए।\n• Firebase App Check: बॉट्स व अनधिकृत API दुरुपयोग से ऐप को सुरक्षित रखने के लिए।\n• Firebase Authentication: केवल अधिकृत Admin CMS सत्यापन के लिए।\nहम कोई भी संवेदनशील संपर्क सूची, लोकेशन (GPS), कैमरा या स्टोरेज मीडिया फ़ाइलें एकत्र नहीं करते।"
                } else {
                    "To operate reliably and securely, Yuvapanel integrates Google Firebase services:\n• Cloud Firestore: Delivers live public listings, deletions, and admin broadcast alerts across devices.\n• Firebase Cloud Messaging (FCM): Delivers opted-in push notifications and powers token diagnostics in Alerts -> Settings.\n• Firebase App Check: Protects backend endpoints from automated abuse and unauthorized traffic.\n• Firebase Authentication: Used exclusively for authorized Admin CMS verification.\nWe do NOT access or collect your contacts, precise GPS location, camera, microphone, or personal media storage."
                }
            )

            // 5. Google AdMob Advertising
            PolicyCard(
                icon = Icons.Default.AdsClick,
                title = if (isHindi) "5. विज्ञापन नीतियाँ (Google AdMob)" else "5. Advertising & AD_ID (Google AdMob)",
                content = if (isHindi) {
                    "इस निःशुल्क छात्र सेवा को चलाने के लिए ऐप Google AdMob द्वारा बैनर और नियंत्रित अंतराल वाले (3-मिनट कूलडाउन) इंटरस्टिशियल विज्ञापन दिखाता है। प्रासंगिक विज्ञापन दिखाने हेतु AdMob मानक Android Advertising ID (AD_ID) और क्रैश/प्रदर्शन सिग्नल का उपयोग कर सकता है। आप अपने फ़ोन की Settings -> Google -> Ads में जाकर कभी भी पर्सनलाइज्ड विज्ञापन बंद (Opt-out / Reset AD_ID) कर सकते हैं।"
                } else {
                    "To keep this service free for students, Yuvapanel displays banner ads and frequency-capped interstitial ads (with a 3-minute cooldown that never blocks Back navigation) via Google AdMob. AdMob may use the Android Advertising ID (AD_ID) and basic diagnostic signals to serve and measure ads. You can reset or opt out of personalized advertising anytime in Android Settings -> Google -> Ads."
                }
            )

            // 6. Data Security, Retention & Children's Privacy
            PolicyCard(
                icon = Icons.Default.Lock,
                title = if (isHindi) "6. डेटा सुरक्षा, प्रतिधारण व बाल गोपनीयता" else "6. Data Security, Retention & Children's Privacy",
                content = if (isHindi) {
                    "• सुरक्षा (Encryption in Transit): Firebase, AdMob और बाहरी पोर्टलों के साथ सभी नेटवर्क संचार HTTPS (TLS/SSL) एन्क्रिप्शन द्वारा सुरक्षित हैं।\n• डेटा प्रतिधारण: आपकी स्थानीय प्रोफाइल व बुकमार्क तब तक डिवाइस पर रहते हैं जब तक आप उन्हें स्वयं डिलीट न करें या ऐप अनइंस्टॉल न करें। FCM टोकन केवल सक्रिय पुश डिलीवरी तक उपयोग होते हैं।\n• बाल गोपनीयता (Children's Privacy): यह ऐप सामान्य छात्रों व परीक्षा उम्मीदवारों के लिए है और जानबूझकर 13 वर्ष से कम आयु के बच्चों से कोई व्यक्तिगत जानकारी एकत्र नहीं करता। यदि किसी बच्चे का डेटा अनजाने में दर्ज हुआ हो, तो कृपया नीचे दिए ईमेल पर लिखें ताकि उसे तुरंत हटाया जा सके।"
                } else {
                    "• Security in Transit: All communication with Firebase, Google AdMob, and external links is encrypted in transit via HTTPS (TLS/SSL).\n• Data Retention: Local profile filters, bookmarks, and search history remain on your device until you clear them, trigger Account & Data Deletion, or uninstall the app. FCM tokens are retained only for active push notification delivery.\n• Children's Privacy: Yuvapanel is intended for students and competitive exam aspirants and does not knowingly collect personal information from children under 13 years of age. If you believe a child has submitted personal data, contact us to have it promptly removed."
                }
            )

            // 7. Your Rights & Data Deletion
            PolicyCard(
                icon = Icons.Default.DeleteOutline,
                title = if (isHindi) "7. आपके अधिकार और खाता/डेटा डिलीट करना" else "7. Your Rights, Account & Data Deletion",
                content = if (isHindi) {
                    "आप ऐप के भीतर से कभी भी अपना पूरा डेटा स्थायी रूप से हटा सकते हैं:\n\n• Profile टैब में जाएं → 'खाता और डेटा डिलीट करें (Delete Account)' पर टैप कर पुष्टि करें। इससे आपका स्थानीय प्रोफाइल, बुकमार्क, खोज इतिहास, नोटिफिकेशन इनबॉक्स व जुड़ा हुआ क्लाउड डेटा तुरंत हट जाता है।\n• आप Alerts → Settings से किसी भी श्रेणी या सभी पुश नोटिफिकेशन को कभी भी बंद कर सकते हैं।\n• मैन्युअल डेटा डिलीशन सहायता के लिए shravanchute68@gmail.com पर ईमेल करें।"
                } else {
                    "You have full control over your data and can permanently erase it directly inside the app:\n\n• Open the Profile tab -> tap 'Delete Account & Data' and confirm. This permanently removes your local profile preferences, saved bookmarks, search history, local notifications, and any linked Firebase Auth / Cloud Firestore records.\n• You can also disable all or specific push categories anytime in Alerts -> Settings, or uninstall the app to remove all local storage.\n• For manual deletion requests or assistance, email shravanchute68@gmail.com."
                }
            )

            // 8. Contact & Grievances
            PolicyCard(
                icon = Icons.Default.Email,
                title = if (isHindi) "8. संपर्क, शिकायत अधिकारी व नीति अपडेट" else "8. Contact, Grievance Officer & Policy Updates",
                content = if (isHindi) {
                    "हम समय-समय पर इस गोपनीयता नीति को अपडेट कर सकते हैं; नया संस्करण तारीख सहित यहीं प्रदर्शित होगा। किसी भी प्रश्न, गोपनीयता अनुरोध या शिकायत के लिए संपर्क करें:\n\n• ईमेल: shravanchute68@gmail.com\n• डेवलपर: Yuvapanel Team\n• देश: भारत (India)"
                } else {
                    "We may update this Privacy Policy periodically to reflect app or policy changes; the latest effective date is always shown at the top. For any privacy questions, data requests, or grievances, contact:\n\n• Email: shravanchute68@gmail.com\n• Developer: Yuvapanel Team\n• Country: India"
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PolicyCard(
    icon: ImageVector,
    title: String,
    content: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(accentColor.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = content,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
        }
    }
}
