const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const {
  onDocumentCreated,
  onDocumentDeleted,
} = require("firebase-functions/v2/firestore");

initializeApp();

// Matches R.string.firestore_database_id in the Android app on yuvapanel-31bc5
const DATABASE_ID = "ai-studio-android-yuvapane-682f9637-cc4f-4dc3-a59b-28652538f60f";

function getCategoryTopic(category) {
  switch (String(category || "").toUpperCase()) {
    case "SCHEME":
      return "interest_schemes";
    case "EXAM":
      return "interest_exams";
    case "SCHOLARSHIP":
      return "interest_scholarships";
    default:
      return "all_students";
  }
}

/**
 * Fires immediately when Admin publishes a new listing to `/listings/{listingId}`.
 * Uses high-priority data-only payload so the Android FirebaseMessagingService
 * applies each user's saved preferences (state, category, hierarchical education)
 * even when the app is killed or backgrounded.
 */
exports.onListingCreated = onDocumentCreated(
  {
    document: "listings/{listingId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const data = snap.data() || {};
    const listingId = String(data.id || event.params.listingId || "");
    if (!listingId) return;

    // Skip pre-loaded InitialData starter batch (seeded with createdAt === 0)
    if (Number(data.createdAt || 0) === 0) {
      return;
    }

    const category = String(data.category || "SCHEME").toUpperCase();
    const topic = getCategoryTopic(category);
    const titleHiText = String(data.titleHi || data.title || "नया अपडेट");
    const titleEnText = String(data.title || data.titleHi || "New Update");
    const sourceName = String(data.sourceName || "Official Portal");
    const deadlineDate = String(data.deadlineDate || "");

    const titleHi = `📢 नई लिस्टिंग: ${titleHiText}`;
    const messageHi = deadlineDate
      ? `${sourceName} द्वारा नई लिस्टिंग जोड़ी गई। अंतिम तिथि: ${deadlineDate}`
      : `${sourceName} द्वारा नई लिस्टिंग जोड़ी गई। विवरण देखने हेतु टैप करें।`;

    const titleEn = `📢 New Listing: ${titleEnText}`;
    const messageEn = deadlineDate
      ? `Added by ${sourceName}. Last date: ${deadlineDate}`
      : `Added by ${sourceName}. Tap to view details.`;

    const payload = {
      topic,
      data: {
        type: "NEW_LISTING",
        target_listing_id: listingId,
        category,
        target_state: String(data.state || "All India"),
        target_education: String(data.educationLevel || "All"),
        title: titleHi,
        message: messageHi,
        title_hi: titleHi,
        message_hi: messageHi,
        title_en: titleEn,
        message_en: messageEn,
      },
      android: {
        priority: "high",
      },
    };

    await getMessaging().send(payload);
  }
);

/**
 * Fires immediately when Admin publishes a global alert to `/broadcast_alerts/{alertId}`.
 */
exports.onBroadcastAlertCreated = onDocumentCreated(
  {
    document: "broadcast_alerts/{alertId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const data = snap.data() || {};
    const title = String(data.title || "📢 Yuvapanel Alert");
    const message = String(data.message || "");
    if (!message) return;

    const category = String(data.category || "GENERAL").toUpperCase();
    const targetListingId = String(data.targetListingId || "");

    const payload = {
      topic: "all_students",
      data: {
        type: category === "DEADLINE" ? "DEADLINE_REMINDER" : "GENERAL",
        category,
        target_listing_id: targetListingId,
        title,
        message,
      },
      android: {
        priority: "high",
      },
    };

    await getMessaging().send(payload);
  }
);

/**
 * Fires immediately when a listing is deleted from `/listings/{listingId}`
 * (via Admin Panel or Firebase Console). Ensures a `/deleted_listings/{listingId}`
 * tombstone exists and dispatches a silent FCM invalidation push to all devices.
 */
exports.onListingDeleted = onDocumentDeleted(
  {
    document: "listings/{listingId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const listingId = String(event.params.listingId || "");
    if (!listingId) return;

    const db = getFirestore(DATABASE_ID);
    await db.collection("deleted_listings").doc(listingId).set(
      {
        id: listingId,
        deletedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const payload = {
      topic: "all_students",
      data: {
        type: "LISTING_DELETED",
        target_listing_id: listingId,
      },
      android: {
        priority: "high",
      },
    };

    await getMessaging().send(payload);
  }
);
