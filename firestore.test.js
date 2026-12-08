const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_123";
const BOB_UID = "bob_student_456";
const ADMIN_EMAIL = "shravanchute68@gmail.com";
const ADMIN_UID = "admin_uid_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validListingPayload(id = "scheme_pm_kisan") {
  return {
    id,
    title: "PM-KISAN Samman Nidhi",
    titleHi: "पीएम-किसान सम्मान निधि",
    description: "Income support scheme for farmers.",
    descriptionHi: "किसानों के लिए आय सहायता योजना।",
    category: "SCHEME",
    state: "All India",
    educationLevel: "All",
    reservationCategory: "All",
    gender: "All",
    eligibilityCriteria: "Landholding farmer families.",
    eligibilityCriteriaHi: "भूमिधारक किसान परिवार।",
    requiredDocuments: "Aadhaar Card, Bank Passbook",
    requiredDocumentsHi: "आधार कार्ड, बैंक पासबुक",
    applicationProcess: "Apply online at pmkisan.gov.in",
    applicationProcessHi: "pmkisan.gov.in पर ऑनलाइन आवेदन करें",
    officialLink: "https://pmkisan.gov.in",
    sourceName: "pmkisan.gov.in",
    announcementDate: "01 Feb 2026",
    deadlineDate: "31 Dec 2026",
    daysRemaining: 45,
    isTrending: true,
    createdAt: Date.now() - 10000,
    updatedAt: new Date(Date.now() - 1000),
  };
}

function validSavedItemPayload(userId, listingId) {
  return {
    listingId,
    userId,
    title: "PM-KISAN Samman Nidhi",
    titleHi: "पीएम-किसान सम्मान निधि",
    category: "SCHEME",
    state: "All India",
    educationLevel: "All",
    deadlineDate: "31 Dec 2026",
    officialLink: "https://pmkisan.gov.in",
    sourceName: "pmkisan.gov.in",
    isSaved: true,
    savedAt: Date.now() - 5000,
    lastSyncedAt: Date.now() - 1000,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- PUBLIC READ & ADMIN RBAC ON /listings ---

test("Public & students can read /listings, but cannot create, update, or delete", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("listings")
      .doc("scheme_1")
      .set(validListingPayload("scheme_1"));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("listings").doc("scheme_1").get());
  await assertSucceeds(unauthDb.collection("listings").get());
  await assertFails(
    unauthDb.collection("listings").doc("scheme_new").set(validListingPayload("scheme_new"))
  );
  await assertFails(unauthDb.collection("listings").doc("scheme_1").delete());

  const studentDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "student@example.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(studentDb.collection("listings").get());
  await assertFails(
    studentDb.collection("listings").doc("scheme_new").set(validListingPayload("scheme_new"))
  );
  await assertFails(
    studentDb.collection("listings").doc("scheme_1").update({ title: "Tampered" })
  );
  await assertFails(studentDb.collection("listings").doc("scheme_1").delete());

  // Spoofed unverified admin email must be rejected
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(
    spoofedAdminDb.collection("listings").doc("scheme_new").set(validListingPayload("scheme_new"))
  );
  await assertFails(spoofedAdminDb.collection("listings").doc("scheme_1").delete());
});

test("Verified email Admin can create, update, and permanently delete /listings; invalid payloads fail", async () => {
  const adminDb = testEnv
    .authenticatedContext("verified_admin", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const payload = validListingPayload("cms_101");
  await assertSucceeds(adminDb.collection("listings").doc("cms_101").set(payload));

  // Partial / merge update preserving immutable id succeeds
  await assertSucceeds(
    adminDb.collection("listings").doc("cms_101").update({
      title: "Updated PM-KISAN Scheme",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable id mutation
  await assertFails(
    adminDb.collection("listings").doc("cms_101").update({
      id: "cms_999",
    })
  );

  // Reject invalid category or ghost keys
  await assertFails(
    adminDb
      .collection("listings")
      .doc("cms_bad_cat")
      .set({ ...validListingPayload("cms_bad_cat"), category: "UNKNOWN" })
  );
  await assertFails(
    adminDb
      .collection("listings")
      .doc("cms_ghost")
      .set({ ...validListingPayload("cms_ghost"), extraField: "hack" })
  );

  // Reject future server timestamp
  await assertFails(
    adminDb
      .collection("listings")
      .doc("cms_future")
      .set({ ...validListingPayload("cms_future"), updatedAt: new Date(Date.now() + 60000) })
  );

  // Permanent delete succeeds for verified admin
  await assertSucceeds(adminDb.collection("listings").doc("cms_101").delete());
});

test("Admin doc holder (/admins/{uid}) can manage /listings; client writes to /admins fail", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({ role: "admin" });
  });

  const adminDocUserDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(adminDocUserDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(aliceDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(aliceDb.collection("admins").get());
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ role: "admin" }));

  await assertSucceeds(
    adminDocUserDb.collection("listings").doc("cms_202").set(validListingPayload("cms_202"))
  );
  await assertSucceeds(adminDocUserDb.collection("listings").doc("cms_202").delete());
});

// --- /broadcast_alerts SECURITY ---

test("Only verified Admins can write /broadcast_alerts; public can read", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("verified_admin", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const alertPayload = {
    id: "alert_1001",
    title: "New Scholarship",
    message: "Apply before deadline",
    category: "SCHOLARSHIP",
    targetListingId: "sch_1",
    createdMillis: Date.now() - 1000,
    timestamp: new Date(Date.now() - 1000),
  };

  await assertFails(unauthDb.collection("broadcast_alerts").doc("alert_1001").set(alertPayload));
  await assertFails(studentDb.collection("broadcast_alerts").doc("alert_1001").set(alertPayload));
  await assertSucceeds(adminDb.collection("broadcast_alerts").doc("alert_1001").set(alertPayload));
  await assertSucceeds(unauthDb.collection("broadcast_alerts").get());
  await assertFails(studentDb.collection("broadcast_alerts").doc("alert_1001").delete());
  await assertSucceeds(adminDb.collection("broadcast_alerts").doc("alert_1001").delete());
});

// --- /users/{userId}/saved_items OWNER ISOLATION ---

test("Saved items enforce strict authenticated owner isolation and DTO schema parity", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validSaved = validSavedItemPayload(ALICE_UID, "scheme_1");

  // Unauthenticated access denied
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("scheme_1").set(validSaved)
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_items").get()
  );

  // Alice can list even when empty, create, query with isSaved == true, update, and delete
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_items").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("scheme_1").set(validSaved)
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_items")
      .where("isSaved", "==", true)
      .get()
  );

  // Bob cannot read, list, write, or delete Alice's saved items
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("scheme_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_items").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("scheme_1").delete()
  );

  // Reject schema violations (e.g. missing @PropertyName("isSaved") serialized as "saved" instead of "isSaved")
  const brokenSaved = { ...validSaved };
  delete brokenSaved.isSaved;
  brokenSaved.saved = true;
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("scheme_2").set(brokenSaved)
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("scheme_1").delete()
  );
});

// --- /fcm_tokens WRITE-ONLY SCHEMA ---

test("FCM tokens allow valid write-only android registration and reject reads/deletes/invalid docs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const tokenId = "fcm_token_valid_device_123456";

  await assertSucceeds(
    unauthDb.collection("fcm_tokens").doc(tokenId).set({
      token: tokenId,
      platform: "android",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reads and deletes forbidden
  await assertFails(unauthDb.collection("fcm_tokens").doc(tokenId).get());
  await assertFails(unauthDb.collection("fcm_tokens").get());
  await assertFails(unauthDb.collection("fcm_tokens").doc(tokenId).delete());

  // Reject wrong platform or mismatched token or future timestamp
  await assertFails(
    unauthDb.collection("fcm_tokens").doc("fcm_token_invalid_platform").set({
      token: "fcm_token_invalid_platform",
      platform: "web",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    unauthDb.collection("fcm_tokens").doc("fcm_token_future_time").set({
      token: "fcm_token_future_time",
      platform: "android",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

// --- /deleted_listings CROSS-DEVICE DELETION TOMBSTONES ---

test("Only verified Admins can write/delete /deleted_listings tombstones; all devices can read", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "student@example.com",
    email_verified: true,
  }).firestore();
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("verified_admin", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const validTombstone = {
    id: "scheme_1",
    deletedBy: "verified_admin",
    deletedAt: new Date(Date.now() - 1000),
  };

  await assertFails(unauthDb.collection("deleted_listings").doc("scheme_1").set(validTombstone));
  await assertFails(studentDb.collection("deleted_listings").doc("scheme_1").set(validTombstone));
  await assertFails(spoofedDb.collection("deleted_listings").doc("scheme_1").set(validTombstone));

  // Reject ghost keys, wrong deletedBy, mismatched id, or future timestamps
  await assertFails(
    adminDb.collection("deleted_listings").doc("scheme_1").set({
      ...validTombstone,
      extra: "hack",
    })
  );
  await assertFails(
    adminDb.collection("deleted_listings").doc("scheme_1").set({
      ...validTombstone,
      deletedBy: ALICE_UID,
    })
  );
  await assertFails(
    adminDb.collection("deleted_listings").doc("scheme_1").set({
      ...validTombstone,
      id: "scheme_2",
    })
  );
  await assertFails(
    adminDb.collection("deleted_listings").doc("scheme_1").set({
      ...validTombstone,
      deletedAt: new Date(Date.now() + 60000),
    })
  );

  // Verified Admin can create and read; students/unauth devices can read list & doc
  await assertSucceeds(adminDb.collection("deleted_listings").doc("scheme_1").set(validTombstone));
  await assertSucceeds(unauthDb.collection("deleted_listings").get());
  await assertSucceeds(studentDb.collection("deleted_listings").doc("scheme_1").get());

  // Only verified Admin can clear tombstone
  await assertFails(studentDb.collection("deleted_listings").doc("scheme_1").delete());
  await assertSucceeds(adminDb.collection("deleted_listings").doc("scheme_1").delete());
});

