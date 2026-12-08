const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const DEV_UID = "dev_789";
const ADMIN_UID = "admin_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function baseAppPayload(overrides = {}) {
  const now = new Date(Date.now() - 3000);
  return {
    packageName: "io.verdant.taskflow",
    name: "TaskFlow Notes",
    developerId: DEV_UID,
    developerUid: DEV_UID,
    developerName: "Verdant Labs",
    categoryId: "productivity",
    categoryLabel: "Productivity",
    appType: "APP",
    shortDescription: "Clean planner",
    fullDescription: "Full planner description",
    whatsNew: "Initial release",
    ratingAverage: 0,
    ratingCount: 0,
    downloadCountLabel: "0",
    downloadCountNumeric: 0,
    viewCount: 0,
    currentVersionName: "1.0.0",
    currentVersionCode: 1,
    fileSizeLabel: "14.2 MB",
    androidCompatibility: "Android 8.0+",
    contentRating: "Everyone",
    approvalStatus: "PENDING_REVIEW",
    published: false,
    forYou: false,
    recommended: false,
    trending: false,
    editorsChoice: false,
    featured: false,
    recentlyAdded: true,
    publishedOrderScore: 20261208,
    accentColorHex: 1475404,
    iconGlyph: "TASK_FLOW",
    monetizationTier: "FREE",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("developers").doc(DEV_UID).get());
  await assertFails(
    unauthDb
      .collection("apps")
      .where("published", "==", true)
      .where("approvalStatus", "==", "APPROVED")
      .get()
  );
  await assertFails(unauthDb.collection("categories").where("active", "==", true).get());
  await assertFails(unauthDb.collection("adminSettings").doc("platform").get());
  await assertFails(unauthDb.collection("auditLogs").get());
});

test("User profile: owner create/update works, self-admin escalation and cross-user PII read fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "admin",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "bn",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("User wishlist and downloads: owner isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("app_taskflow").set({
      appId: "app_taskflow",
      appName: "TaskFlow Notes",
      developerName: "Verdant Labs",
      addedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wishlist").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("downloads").doc("dl_1").set({
      appId: "app_taskflow",
      appName: "TaskFlow Notes",
      versionName: "3.4.2",
      versionCode: 30402,
      sha256Checksum: "a".repeat(64),
      downloadedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("downloads").get());
});

test("Developer registration, approval, and app/version submission rules", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({ active: true });
    await ctx.firestore().collection("users").doc(DEV_UID).set({
      userId: DEV_UID,
      displayName: "Dev User",
      email: "dev@example.com",
      role: "user",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    });
  });

  const devDb = testEnv.authenticatedContext(DEV_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Developer cannot self-approve during registration
  await assertFails(
    devDb.collection("developers").doc(DEV_UID).set({
      developerId: DEV_UID,
      uid: DEV_UID,
      fullName: "Dev Studio Owner",
      developerName: "Verdant Labs",
      email: "dev@example.com",
      contactInfo: "support@verdant.io",
      accountStatus: "ACTIVE",
      approvalStatus: "APPROVED",
      totalViews: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid pending registration succeeds
  await assertSucceeds(
    devDb.collection("developers").doc(DEV_UID).set({
      developerId: DEV_UID,
      uid: DEV_UID,
      fullName: "Dev Studio Owner",
      developerName: "Verdant Labs",
      email: "dev@example.com",
      contactInfo: "support@verdant.io",
      accountStatus: "PENDING",
      approvalStatus: "PENDING_REVIEW",
      totalViews: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unapproved developer cannot submit apps yet
  await assertFails(
    devDb.collection("apps").doc("app_new_1").set(baseAppPayload())
  );

  // Admin approves developer and updates user role
  await assertSucceeds(
    adminDb.collection("developers").doc(DEV_UID).update({
      accountStatus: "ACTIVE",
      approvalStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(DEV_UID).update({
      role: "developer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Approved developer cannot self-publish app
  await assertFails(
    devDb.collection("apps").doc("app_new_1").set(
      baseAppPayload({ approvalStatus: "APPROVED", published: true })
    )
  );

  // Approved developer CAN submit app in PENDING_REVIEW + published=false
  await assertSucceeds(
    devDb.collection("apps").doc("app_new_1").set(baseAppPayload())
  );

  // Approved developer CAN submit a pending APK version
  await assertSucceeds(
    devDb
      .collection("apps")
      .doc("app_new_1")
      .collection("versions")
      .doc("v_100")
      .set({
        appId: "app_new_1",
        developerUid: DEV_UID,
        packageName: "io.verdant.taskflow",
        versionName: "1.0.0",
        versionCode: 1,
        releaseNotes: "Initial verified build",
        minAndroidVersion: "Android 8.0+",
        fileSizeLabel: "14.2 MB",
        fileSizeBytes: 14889779,
        sha256Checksum: "b".repeat(64),
        securityStatus: "PENDING",
        approvedAndPublished: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Regular user Alice cannot see pending app or pending version
  await assertFails(aliceDb.collection("apps").doc("app_new_1").get());
  await assertFails(
    aliceDb.collection("apps").doc("app_new_1").collection("versions").doc("v_100").get()
  );

  // Admin approves version and publishes app + logs immutable audit entry
  await assertSucceeds(
    adminDb
      .collection("apps")
      .doc("app_new_1")
      .collection("versions")
      .doc("v_100")
      .update({
        securityStatus: "PASSED",
        approvedAndPublished: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertSucceeds(
    adminDb.collection("apps").doc("app_new_1").update({
      approvalStatus: "APPROVED",
      published: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("auditLogs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorRole: "admin",
      action: "APPROVE_AND_PUBLISH_APP",
      targetCollection: "apps",
      targetId: "app_new_1",
      details: "Verified SHA-256 and approved TaskFlow Notes v1.0.0",
      createdAt: now,
    })
  );

  // Audit logs cannot be updated or deleted even by admin
  await assertFails(
    adminDb.collection("auditLogs").doc("log_1").update({ details: "tampered" })
  );
  await assertFails(adminDb.collection("auditLogs").doc("log_1").delete());

  // Now Alice can read the published app and published version
  await assertSucceeds(aliceDb.collection("apps").doc("app_new_1").get());
  await assertSucceeds(
    aliceDb.collection("apps").doc("app_new_1").collection("versions").doc("v_100").get()
  );
});

test("Email spoofing check and adminSettings protection", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "dominuz83@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedDb.collection("adminSettings").doc("platform").set({
      maintenanceMode: false,
      requireApkChecksum: true,
      allowDeveloperRegistrations: true,
      monetizationEnabled: true,
      featuredBannerTitle: "PLAYHUB",
      updatedBy: "spoof_uid",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
