const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_999";
const BOOTSTRAP_ADMIN_EMAIL = "jha518379@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const validSha256 = "a".repeat(64);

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

function baseUserPayload(uid, overrides = {}) {
  return {
    userId: uid,
    displayName: "Alice Dev",
    username: "alice_dev",
    usernameLower: "alice_dev",
    email: "alice@example.com",
    profileCompleted: true,
    verifiedBadge: false,
    suspended: false,
    role: "user",
    createdAt: pastDate(10000),
    updatedAt: pastDate(10000),
    ...overrides,
  };
}

function basePublicCreatorPayload(uid, overrides = {}) {
  return {
    userId: uid,
    username: "alice_dev",
    usernameLower: "alice_dev",
    displayName: "Alice Dev",
    verifiedBadge: false,
    suspended: false,
    uploadedCount: 0,
    createdAt: pastDate(10000),
    updatedAt: pastDate(10000),
    ...overrides,
  };
}

function baseAppPayload(uploaderId, overrides = {}) {
  return {
    uploaderId,
    uploaderName: "Alice Dev",
    uploaderUsername: "alice_dev",
    name: "Nova Launcher Pro",
    packageName: "com.alice.novalauncher",
    shortDescription: "Fast minimalist launcher for Android devices.",
    fullDescription: "A fast, dark-mode Android launcher built with Material 3 and smooth animations.",
    category: "Personalization",
    versionName: "1.0.0",
    versionCode: 1,
    whatsNew: "Initial marketplace release",
    developerName: "Alice Studio",
    appSizeBytes: 12450000,
    minAndroidVersion: "8.0",
    minSdk: 26,
    iconUrl: "https://example.com/icon.png",
    screenshotUrls: ["https://example.com/s1.png", "https://example.com/s2.png"],
    apkUrl: "https://example.com/app.apk",
    apkSha256: validSha256,
    securityCheckSummary: "APK archive & manifest verified",
    status: "pending",
    featured: false,
    trendingScore: 0,
    downloadCount: 0,
    averageRating: 0,
    reviewCount: 0,
    createdAt: pastDate(10000),
    updatedAt: pastDate(10000),
    ...overrides,
  };
}

test("Users & Usernames: PII isolated; unique username enforced; public creator lookup allowed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Unauthenticated cannot read or write users
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());

  // Alice creates valid profile and claims unique username
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(baseUserPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_dev").set(basePublicCreatorPayload(ALICE_UID))
  );

  // Bob cannot claim the exact same usernameLower
  await assertFails(
    bobDb.collection("usernames").doc("alice_dev").set(basePublicCreatorPayload(BOB_UID))
  );

  // Public (guest) can search/read /usernames directory
  await assertSucceeds(unauthDb.collection("usernames").doc("alice_dev").get());
  await assertSucceeds(unauthDb.collection("usernames").get());

  // Alice cannot self-promote to admin or verifiedBadge
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verifiedBadge: true,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read Alice's private /users doc (PII isolation) or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Alice can change her username handle cleanly without spoofing verifiedBadge
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_new").set(
      basePublicCreatorPayload(ALICE_UID, { username: "alice_new", usernameLower: "alice_new" })
    )
  );
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_dev").delete());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "alice_new",
      usernameLower: "alice_new",
      updatedAt: pastDate(1000),
    })
  );
});

test("Applications: public only reads approved; completed non-suspended publisher creates pending; admin moderates", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(
      baseUserPayload(ALICE_UID, { profileCompleted: true })
    );
    await ctx.firestore().collection("users").doc(BOB_UID).set(
      baseUserPayload(BOB_UID, { profileCompleted: false, suspended: true })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: BOOTSTRAP_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Bob (incomplete/suspended) cannot upload an APK
  await assertFails(
    bobDb.collection("applications").doc("app_bob").set(baseAppPayload(BOB_UID))
  );

  // Alice cannot bypass review by setting status='approved' on create
  await assertFails(
    aliceDb.collection("applications").doc("app_bypass").set(
      baseAppPayload(ALICE_UID, { status: "approved" })
    )
  );

  // Verified admin CAN create an application directly with status='approved'
  await assertSucceeds(
    adminDb.collection("applications").doc("app_admin_live").set(
      baseAppPayload(ADMIN_UID, { status: "approved" })
    )
  );

  // Alice creates valid pending application
  await assertSucceeds(
    aliceDb.collection("applications").doc("app_1").set(baseAppPayload(ALICE_UID))
  );

  // Alice can update her own pending application including uploaderUsername
  await assertSucceeds(
    aliceDb.collection("applications").doc("app_1").update({
      uploaderUsername: "alice_new",
      whatsNew: "Updated release notes",
      status: "pending",
      updatedAt: pastDate(1000),
    })
  );

  // Guest & Bob cannot read pending app; Alice and Admin can
  await assertFails(unauthDb.collection("applications").doc("app_1").get());
  await assertFails(bobDb.collection("applications").doc("app_1").get());
  await assertSucceeds(aliceDb.collection("applications").doc("app_1").get());
  await assertSucceeds(adminDb.collection("applications").doc("app_1").get());

  // Unfiltered list on applications fails for unauth
  await assertFails(unauthDb.collection("applications").get());

  // Non-admin cannot approve app
  await assertFails(
    aliceDb.collection("applications").doc("app_1").update({
      status: "approved",
      updatedAt: pastDate(1000),
    })
  );

  // Spoofed unverified admin email fails
  const spoofAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: BOOTSTRAP_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofAdminDb.collection("applications").doc("app_1").update({
      status: "approved",
      updatedAt: pastDate(1000),
    })
  );

  // Real verified admin approves app
  await assertSucceeds(
    adminDb.collection("applications").doc("app_1").update({
      status: "approved",
      featured: true,
      updatedAt: pastDate(1000),
    })
  );

  // Now guest & Bob can query approved apps
  await assertSucceeds(
    unauthDb.collection("applications").where("status", "==", "approved").get()
  );
  await assertSucceeds(unauthDb.collection("applications").doc("app_1").get());
});

test("Reviews, Reports, Categories, Downloads & Notifications enforce strict ownership and bounds", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(baseUserPayload(ALICE_UID));
    await db.collection("users").doc(BOB_UID).set(baseUserPayload(BOB_UID, { username: "bob_dev", usernameLower: "bob_dev" }));
    await db.collection("applications").doc("app_1").set(baseAppPayload(ALICE_UID, { status: "approved" }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: BOOTSTRAP_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Category: non-admin write fails, admin write succeeds, public read succeeds
  await assertFails(
    aliceDb.collection("categories").doc("cat_games").set({
      name: "Games",
      slug: "games",
      iconKey: "games",
      sortOrder: 1,
      active: true,
      appCount: 0,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    adminDb.collection("categories").doc("cat_games").set({
      name: "Games",
      slug: "games",
      iconKey: "games",
      sortOrder: 1,
      active: true,
      appCount: 0,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Review: deterministic doc ID app_1_bob_uid_456 required
  await assertFails(
    bobDb.collection("reviews").doc("random_id").set({
      appId: "app_1",
      userId: BOB_UID,
      username: "Bob",
      rating: 5,
      comment: "Great app!",
      status: "visible",
      reportCount: 0,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    bobDb.collection("reviews").doc(`app_1_${BOB_UID}`).set({
      appId: "app_1",
      userId: BOB_UID,
      username: "Bob",
      rating: 5,
      comment: "Awesome launcher!",
      status: "visible",
      reportCount: 0,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  // Alice cannot overwrite Bob's review
  await assertFails(
    aliceDb.collection("reviews").doc(`app_1_${BOB_UID}`).update({
      comment: "Hacked!",
      updatedAt: pastDate(1000),
    })
  );

  // Report: Bob creates report, Alice cannot read Bob's report, Admin can
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      targetType: "app",
      targetId: "app_1",
      appId: "app_1",
      reporterId: BOB_UID,
      reason: "Suspicious permissions",
      details: "Requests unusual background access",
      status: "open",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertSucceeds(adminDb.collection("reports").doc("rep_1").get());

  // User Downloads & Notifications subcollections isolated to owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("downloads").doc("dl_1").set({
      userId: ALICE_UID,
      appId: "app_1",
      appName: "Nova Launcher Pro",
      packageName: "com.alice.novalauncher",
      versionName: "1.0.0",
      versionCode: 1,
      appSizeBytes: 12450000,
      sha256: validSha256,
      verified: true,
      status: "completed",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("downloads").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      userId: ALICE_UID,
      title: "Upload Submitted",
      body: "Nova Launcher Pro is pending admin review.",
      type: "upload_submitted",
      relatedAppId: "app_1",
      read: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
});

test("Cloud Firestore media & chunked APK packages enforce auth, owner spoofing protection, and size limits", async () => {
  const { createRequire } = require("node:module");
  const rutRequire = createRequire(require.resolve("@firebase/rules-unit-testing"));
  const fbCompat = rutRequire("firebase/compat/app").default;
  rutRequire("firebase/compat/firestore");
  const sampleBytes = fbCompat.firestore.Blob.fromUint8Array(new Uint8Array([1, 2, 3, 4, 5]));

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Media blob: unauthenticated cannot create, Alice can create & anyone can get by ID, Bob cannot spoof owner or delete
  await assertFails(
    unauthDb.collection("app_media").doc("med_1").set({
      ownerId: ALICE_UID,
      contentType: "image/jpeg",
      data: sampleBytes,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("app_media").doc("med_1").set({
      ownerId: ALICE_UID,
      contentType: "image/jpeg",
      data: sampleBytes,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(unauthDb.collection("app_media").doc("med_1").get());
  await assertFails(unauthDb.collection("app_media").get());
  await assertFails(bobDb.collection("app_media").doc("med_1").delete());

  // APK package & chunk: owner can upload chunks and manifest, guest can download by ID, Bob cannot tamper
  await assertSucceeds(
    aliceDb.collection("apk_packages").doc("app_cloud_1").collection("chunks").doc("chunk_0").set({
      uploaderId: ALICE_UID,
      chunkIndex: 0,
      data: sampleBytes,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("apk_packages").doc("app_cloud_1").set({
      uploaderId: ALICE_UID,
      totalChunks: 1,
      totalBytes: 5,
      sha256: validSha256,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(unauthDb.collection("apk_packages").doc("app_cloud_1").get());
  await assertSucceeds(unauthDb.collection("apk_packages").doc("app_cloud_1").collection("chunks").doc("chunk_0").get());
  await assertFails(bobDb.collection("apk_packages").doc("app_cloud_1").delete());
  await assertFails(
    bobDb.collection("apk_packages").doc("app_cloud_1").collection("chunks").doc("chunk_1").set({
      uploaderId: ALICE_UID,
      chunkIndex: 1,
      data: sampleBytes,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // 100 MB chunked APK manifest succeeds, > 100 MB fails
  await assertSucceeds(
    aliceDb.collection("apk_packages").doc("app_cloud_100mb").set({
      uploaderId: ALICE_UID,
      totalChunks: 150,
      totalBytes: 104857600,
      sha256: validSha256,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(
    aliceDb.collection("apk_packages").doc("app_cloud_too_big").set({
      uploaderId: ALICE_UID,
      totalChunks: 151,
      totalBytes: 104857601,
      sha256: validSha256,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
});

test("APK Update Requests: only owner submits valid higher-version same-package update; pending protects live APK; admin approves/rejects", async () => {
  const assert = require("node:assert/strict");
  const certA = "c".repeat(64);
  const certB = "d".repeat(64);
  const oldSha = "a".repeat(64);
  const newSha = "b".repeat(64);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(baseUserPayload(ALICE_UID));
    await db.collection("users").doc(BOB_UID).set(baseUserPayload(BOB_UID, { username: "bob_dev", usernameLower: "bob_dev" }));
    await db.collection("applications").doc("app_live_1").set(
      baseAppPayload(ALICE_UID, {
        status: "approved",
        versionName: "1.0.0",
        versionCode: 1,
        apkUrl: "firestore-apk://app_live_1",
        apkSha256: oldSha,
        signingCertSha256: certA,
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: BOOTSTRAP_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  function baseUpdatePayload(overrides = {}) {
    return {
      appId: "app_live_1",
      appName: "Nova Launcher Pro",
      packageName: "com.alice.novalauncher",
      appIconUrl: "https://example.com/icon.png",
      uploaderId: ALICE_UID,
      uploaderName: "Alice Dev",
      uploaderUsername: "alice_dev",
      uploaderEmail: "alice@example.com",
      previousVersionName: "1.0.0",
      previousVersionCode: 1,
      previousApkUrl: "firestore-apk://app_live_1",
      newVersionName: "1.1.0",
      newVersionCode: 2,
      apkUrl: "firestore-apk://upd_req_1",
      apkSha256: newSha,
      appSizeBytes: 13000000,
      minSdk: 26,
      minAndroidVersion: "8.0",
      signingCertSha256: certA,
      securityCheckSummary: "Archive & AndroidManifest.xml verified",
      updateNotes: "Bug fixes and faster launcher drawer.",
      status: "pending",
      adminId: "",
      rejectionReason: "",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
      ...overrides,
    };
  }

  // 1. Bob cannot submit an update for Alice's app
  await assertFails(
    bobDb.collection("apk_update_requests").doc("upd_bob").set(
      baseUpdatePayload({ uploaderId: BOB_UID })
    )
  );

  // 2. Alice cannot submit an update with a mismatched package name, lower/equal versionCode, or mismatched signing cert
  await assertFails(
    aliceDb.collection("apk_update_requests").doc("upd_bad_pkg").set(
      baseUpdatePayload({ packageName: "com.evil.other" })
    )
  );
  await assertFails(
    aliceDb.collection("apk_update_requests").doc("upd_bad_ver").set(
      baseUpdatePayload({ newVersionCode: 1 })
    )
  );
  await assertFails(
    aliceDb.collection("apk_update_requests").doc("upd_bad_cert").set(
      baseUpdatePayload({ signingCertSha256: certB })
    )
  );

  // 3. Alice cannot auto-approve her own update or directly overwrite live approved apkUrl
  await assertFails(
    aliceDb.collection("apk_update_requests").doc("upd_self_approve").set(
      baseUpdatePayload({ status: "approved" })
    )
  );
  await assertFails(
    aliceDb.collection("applications").doc("app_live_1").update({
      apkUrl: "firestore-apk://upd_req_1",
      versionCode: 2,
      updatedAt: pastDate(1000),
    })
  );

  // 4. Alice submits valid pending update request and marks latestUpdateStatus = pending on her listing
  await assertSucceeds(
    aliceDb.collection("apk_update_requests").doc("upd_req_1").set(baseUpdatePayload())
  );
  await assertSucceeds(
    aliceDb.collection("applications").doc("app_live_1").update({
      latestUpdateStatus: "pending",
      latestUpdateRejectionReason: "",
      latestUpdateRequestId: "upd_req_1",
      updatedAt: pastDate(1000),
    })
  );

  // 5. Query alignment: Alice lists own update requests, Admin lists all, guest & Bob denied, live listing still serves old v1 APK
  await assertSucceeds(aliceDb.collection("apk_update_requests").where("uploaderId", "==", ALICE_UID).get());
  await assertSucceeds(adminDb.collection("apk_update_requests").get());
  await assertFails(unauthDb.collection("apk_update_requests").doc("upd_req_1").get());
  await assertFails(bobDb.collection("apk_update_requests").doc("upd_req_1").get());
  await assertFails(bobDb.collection("apk_update_requests").where("uploaderId", "==", ALICE_UID).get());
  const publicDuringReview = await unauthDb.collection("applications").doc("app_live_1").get();
  assert.equal(publicDuringReview.data().apkUrl, "firestore-apk://app_live_1");
  assert.equal(publicDuringReview.data().versionCode, 1);

  // 6. Admin rejects update request; old approved APK remains unchanged
  await assertSucceeds(
    adminDb.collection("apk_update_requests").doc("upd_req_1").update({
      status: "rejected",
      adminId: ADMIN_UID,
      adminReviewedAt: pastDate(500),
      rejectionReason: "Crash on startup observed.",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("applications").doc("app_live_1").update({
      latestUpdateStatus: "rejected",
      latestUpdateRejectionReason: "Crash on startup observed.",
      latestUpdateRequestId: "upd_req_1",
      updatedAt: pastDate(500),
    })
  );
  const afterReject = await unauthDb.collection("applications").doc("app_live_1").get();
  assert.equal(afterReject.data().apkUrl, "firestore-apk://app_live_1");
  assert.equal(afterReject.data().versionCode, 1);

  // 7. Alice submits corrected update v1.2.0 (code 3); Admin approves and replaces active APK while preserving listing details
  await assertSucceeds(
    aliceDb.collection("apk_update_requests").doc("upd_req_2").set(
      baseUpdatePayload({
        newVersionName: "1.2.0",
        newVersionCode: 3,
        apkUrl: "firestore-apk://upd_req_2",
        updateNotes: "Fixed startup crash and improved performance.",
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("apk_update_requests").doc("upd_req_2").update({
      status: "approved",
      adminId: ADMIN_UID,
      adminReviewedAt: pastDate(200),
      rejectionReason: "",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb.collection("applications").doc("app_live_1").update({
      apkUrl: "firestore-apk://upd_req_2",
      apkSha256: newSha,
      appSizeBytes: 13000000,
      versionName: "1.2.0",
      versionCode: 3,
      whatsNew: "Fixed startup crash and improved performance.",
      latestUpdateStatus: "approved",
      latestUpdateRejectionReason: "",
      latestUpdateRequestId: "upd_req_2",
      updatedAt: pastDate(200),
    })
  );
  const afterApprove = await unauthDb.collection("applications").doc("app_live_1").get();
  assert.equal(afterApprove.data().apkUrl, "firestore-apk://upd_req_2");
  assert.equal(afterApprove.data().versionCode, 3);
  assert.equal(afterApprove.data().versionName, "1.2.0");
  assert.equal(afterApprove.data().name, "Nova Launcher Pro");
  assert.equal(afterApprove.data().category, "Personalization");
  assert.equal(afterApprove.data().status, "approved");

  // 8. Bob can still download and update aggregate rating stats on the newly updated approved app (Tier 3 & Tier 4)
  await assertSucceeds(
    bobDb.collection("applications").doc("app_live_1").update({
      downloadCount: 1,
      trendingScore: 2,
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    bobDb.collection("applications").doc("app_live_1").update({
      averageRating: 5.0,
      reviewCount: 1,
      updatedAt: pastDate(50),
    })
  );
});
