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

test("Unauthenticated user: denied across profiles, sessions, messages, and recapProjects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("recapProjects").get()
  );
});

test("UserProfile: owner can create and update, rejects shadow fields and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      greetingName: "Ko",
      preferredMode: "CHAT",
      preferredModel: "gemini-4-hydrogen",
      preferredVoice: "Burmese Natural Female",
      preferredAspectRatio: "9:16",
      darkThemeMode: "DARK",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      greetingName: "Ko Min",
      preferredMode: "RECAP",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("ChatSession and ChatMessage: Kotlin-mirrored create, list, and immutability guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        title: "TikTok Movie Recap",
        mode: "RECAP",
        lastMessagePreview: "Translating clip to Burmese...",
        sourceUrl: "https://www.tiktok.com/@demo/video/12345",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        sessionId: "sess_1",
        role: "USER",
        text: "Recap this video in Burmese storytelling voice",
        attachmentType: "LINK",
        attachmentLabel: "TikTok Clip",
        modelUsed: "gemini-4-hydrogen",
        createdAt: now,
      })
  );

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_2")
      .set({
        id: "sess_2",
        userId: ALICE_UID,
        title: "Invalid",
        mode: "CHAT",
        lastMessagePreview: "",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .orderBy("updatedAt", "desc")
      .get()
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
});

test("RecapProject: valid create, partial editor update, future timestamp rejection, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recapProjects")
      .doc("proj_1")
      .set({
        userId: ALICE_UID,
        title: "Action Scene Recap",
        voiceProfile: "Burmese Storytelling Male",
        aspectRatio: "9:16",
        resolution: "1080p",
        blurEnabled: true,
        blurX: 0.1,
        blurY: 0.78,
        blurWidth: 0.8,
        blurHeight: 0.14,
        blurIntensity: 0.75,
        antiCopyrightEnabled: true,
        watermarkText: "Firechatai",
        voiceVolume: 1.0,
        bgmVolume: 0.25,
        trimStartMs: 0,
        trimEndMs: 15000,
        status: "DRAFT",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recapProjects")
      .doc("proj_1")
      .update({
        blurY: 0.82,
        resolution: "4K",
        status: "EXPORTED",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recapProjects")
      .doc("proj_1")
      .update({
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("recapProjects")
      .doc("proj_1")
      .get()
  );
});

test("SharedMessageLink: create, get by signed-in user, deny list and non-author delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("shared_links").doc("share_abc123").set({
      shareId: "share_abc123",
      shareUrl: "https://firechat.ai/m/share_abc123",
      sessionId: "sess_1",
      messageId: "msg_1",
      authorUid: ALICE_UID,
      authorName: "Alice",
      role: "MODEL",
      messageText: "Hello world response",
      promptText: "Say hello",
      modelUsed: "claude-opus-5-5",
      attachmentType: "NONE",
      createdAtMs: Date.now() - 2000,
      createdAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("shared_links").doc("share_abc123").get());
  await assertFails(bobDb.collection("shared_links").get());
  await assertFails(bobDb.collection("shared_links").doc("share_abc123").delete());
  await assertSucceeds(aliceDb.collection("shared_links").doc("share_abc123").delete());
});

test("VIP Entitlements: owner read-only without valid key, cross-user denied, admin full control", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const now = new Date(Date.now() - 2000);
  const futureExpiry = Date.now() + 30 * 86400000;

  // Regular user CANNOT self-activate VIP directly without a matching ACTIVE vip_key transaction
  await assertFails(
    aliceDb.collection("vip_entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      vipTier: "VIP_V3",
      vipExpiresAtMs: futureExpiry,
      vipActivationSource: "ADMIN_DIRECT",
      vipKeyCode: "",
      activatedByEmail: "alice@example.com",
      note: "Self hack",
      updatedAtMs: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can directly activate Alice's VIP_V2
  await assertSucceeds(
    adminDb.collection("vip_entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      vipTier: "VIP_V2",
      vipExpiresAtMs: futureExpiry,
      vipActivationSource: "ADMIN_DIRECT",
      vipKeyCode: "",
      activatedByEmail: "ommarwin20241998@gmail.com",
      note: "Direct Admin Activation (VIP v2)",
      updatedAtMs: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read own entitlement; Bob cannot read/update Alice's entitlement
  await assertSucceeds(aliceDb.collection("vip_entitlements").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("vip_entitlements").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("vip_entitlements").get());
  await assertSucceeds(adminDb.collection("vip_entitlements").get());
});

test("VIP Keys: admin creates/lists/revokes, atomic user redemption succeeds once, double/revoked/expired redeem fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_2", { email: "firechatmyanmar@gmail.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 2000);
  const keyCode = "FC-V1-ABCD-1234";
  const revokedCode = "FC-V2-DEAD-BEEF";
  const expiredCode = "FC-V3-OLD0-0001";

  // Regular user cannot create or list VIP keys
  await assertFails(aliceDb.collection("vip_keys").get());
  await assertFails(
    aliceDb.collection("vip_keys").doc(keyCode).set({
      code: keyCode,
      tier: "VIP_V1",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: 0,
      note: "Self key",
      createdByEmail: "alice@example.com",
      createdAtMs: Date.now() - 2000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Admin creates ACTIVE key + a second key to revoke + an expired key
  await assertSucceeds(
    adminDb.collection("vip_keys").doc(keyCode).set({
      code: keyCode,
      tier: "VIP_V1",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: 0,
      note: "Promo 30d",
      createdByEmail: "firechatmyanmar@gmail.com",
      createdAtMs: Date.now() - 2000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("vip_keys").doc(revokedCode).set({
      code: revokedCode,
      tier: "VIP_V2",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: 0,
      note: "To revoke",
      createdByEmail: "firechatmyanmar@gmail.com",
      createdAtMs: Date.now() - 2000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("vip_keys").doc(revokedCode).update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("vip_keys").doc(expiredCode).set({
      code: expiredCode,
      tier: "VIP_V3",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: Date.now() - 10000,
      note: "Expired",
      createdByEmail: "firechatmyanmar@gmail.com",
      createdAtMs: Date.now() - 20000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Non-atomic key update without updating entitlement MUST fail
  await assertFails(
    aliceDb.collection("vip_keys").doc(keyCode).update({
      status: "REDEEMED",
      redeemedByUid: ALICE_UID,
      redeemedByEmail: "alice@example.com",
      redeemedAtMs: Date.now() - 100,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Atomic batch redemption by Alice succeeds
  const redeemTime = new Date(Date.now() - 100);
  const newExpiryMs = Date.now() + 30 * 86400000 - 5000;
  const aliceBatch = aliceDb.batch();
  aliceBatch.update(aliceDb.collection("vip_keys").doc(keyCode), {
    status: "REDEEMED",
    redeemedByUid: ALICE_UID,
    redeemedByEmail: "alice@example.com",
    redeemedAtMs: Date.now() - 100,
    updatedAt: redeemTime,
  });
  aliceBatch.set(aliceDb.collection("vip_entitlements").doc(ALICE_UID), {
    userId: ALICE_UID,
    vipTier: "VIP_V1",
    vipExpiresAtMs: newExpiryMs,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: keyCode,
    activatedByEmail: "firechatmyanmar@gmail.com",
    note: `Activated via key ${keyCode}`,
    updatedAtMs: Date.now() - 100,
    createdAt: redeemTime,
    updatedAt: redeemTime,
  });
  await assertSucceeds(aliceBatch.commit());

  // Bob cannot redeem the already-REDEEMED key
  const bobBatchAlreadyUsed = bobDb.batch();
  bobBatchAlreadyUsed.update(bobDb.collection("vip_keys").doc(keyCode), {
    status: "REDEEMED",
    redeemedByUid: BOB_UID,
    redeemedByEmail: "bob@example.com",
    redeemedAtMs: Date.now() - 50,
    updatedAt: new Date(Date.now() - 50),
  });
  bobBatchAlreadyUsed.set(bobDb.collection("vip_entitlements").doc(BOB_UID), {
    userId: BOB_UID,
    vipTier: "VIP_V1",
    vipExpiresAtMs: Date.now() + 30 * 86400000 - 5000,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: keyCode,
    activatedByEmail: "firechatmyanmar@gmail.com",
    note: `Activated via key ${keyCode}`,
    updatedAtMs: Date.now() - 50,
    createdAt: new Date(Date.now() - 50),
    updatedAt: new Date(Date.now() - 50),
  });
  await assertFails(bobBatchAlreadyUsed.commit());

  // Bob cannot redeem a REVOKED or EXPIRED key
  const bobBatchRevoked = bobDb.batch();
  bobBatchRevoked.update(bobDb.collection("vip_keys").doc(revokedCode), {
    status: "REDEEMED",
    redeemedByUid: BOB_UID,
    redeemedByEmail: "bob@example.com",
    redeemedAtMs: Date.now() - 50,
    updatedAt: new Date(Date.now() - 50),
  });
  bobBatchRevoked.set(bobDb.collection("vip_entitlements").doc(BOB_UID), {
    userId: BOB_UID,
    vipTier: "VIP_V2",
    vipExpiresAtMs: Date.now() + 30 * 86400000 - 5000,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: revokedCode,
    activatedByEmail: "firechatmyanmar@gmail.com",
    note: `Activated via key ${revokedCode}`,
    updatedAtMs: Date.now() - 50,
    createdAt: new Date(Date.now() - 50),
    updatedAt: new Date(Date.now() - 50),
  });
  await assertFails(bobBatchRevoked.commit());

  const bobBatchExpired = bobDb.batch();
  bobBatchExpired.update(bobDb.collection("vip_keys").doc(expiredCode), {
    status: "REDEEMED",
    redeemedByUid: BOB_UID,
    redeemedByEmail: "bob@example.com",
    redeemedAtMs: Date.now() - 50,
    updatedAt: new Date(Date.now() - 50),
  });
  bobBatchExpired.set(bobDb.collection("vip_entitlements").doc(BOB_UID), {
    userId: BOB_UID,
    vipTier: "VIP_V3",
    vipExpiresAtMs: Date.now() + 30 * 86400000 - 5000,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: expiredCode,
    activatedByEmail: "firechatmyanmar@gmail.com",
    note: `Activated via key ${expiredCode}`,
    updatedAtMs: Date.now() - 50,
    createdAt: new Date(Date.now() - 50),
    updatedAt: new Date(Date.now() - 50),
  });
  await assertFails(bobBatchExpired.commit());
});

test("VIP Payment Requests & Daily Quotas: submit pending MMK request, block self-approval, allow admin approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const now = new Date(Date.now() - 2000);

  // User cannot submit pre-approved payment request
  await assertFails(
    aliceDb.collection("vip_payment_requests").doc("pay_cheat").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      requestedTier: "VIP_V3",
      amountMmk: 250000,
      paymentMethod: "KBZPay",
      transactionRef: "KBZ999",
      receiptBase64: "",
      userNote: "",
      status: "APPROVED",
      adminNote: "",
      reviewedByEmail: "",
      reviewedAtMs: 0,
      grantedDurationDays: 30,
      createdAtMs: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid PENDING MMK payment request succeeds
  await assertSucceeds(
    aliceDb.collection("vip_payment_requests").doc("pay_alice_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      requestedTier: "VIP_V2",
      amountMmk: 75000,
      paymentMethod: "WavePay",
      transactionRef: "WV-882910",
      receiptBase64: "",
      userNote: "Paid 75,000 MMK",
      status: "PENDING",
      adminNote: "",
      reviewedByEmail: "",
      reviewedAtMs: 0,
      grantedDurationDays: 30,
      createdAtMs: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered own-request list (including indexed ordered/limited query) succeeds; unfiltered fails for regular users; cross-user read fails
  await assertSucceeds(
    aliceDb.collection("vip_payment_requests").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb
      .collection("vip_payment_requests")
      .where("userId", "==", ALICE_UID)
      .orderBy("createdAtMs", "desc")
      .limit(20)
      .get()
  );
  await assertFails(aliceDb.collection("vip_payment_requests").get());
  await assertFails(bobDb.collection("vip_payment_requests").doc("pay_alice_1").get());
  await assertFails(
    aliceDb.collection("vip_payment_requests").doc("pay_alice_1").update({
      status: "APPROVED",
      reviewedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can list and approve payment request + set entitlement
  await assertSucceeds(adminDb.collection("vip_payment_requests").get());
  await assertSucceeds(
    adminDb.collection("vip_payment_requests").doc("pay_alice_1").update({
      status: "APPROVED",
      adminNote: "Verified WavePay",
      reviewedByEmail: "ommarwin20241998@gmail.com",
      reviewedAtMs: Date.now() - 200,
      grantedDurationDays: 30,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Daily usage quotas subcollection
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_quotas")
      .doc("2026-12-15")
      .set({
        userId: ALICE_UID,
        dateKey: "2026-12-15",
        chatCount: 3,
        voiceCount: 1,
        videoCount: 0,
        recapCount: 1,
        updatedAt: new Date(Date.now() - 200),
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("usage_quotas")
      .doc("2026-12-15")
      .get()
  );
});

test("VIP Email Entitlements: admin sets/updates by email, owner reads own email entitlement, cross-user and self-write denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "Alice@Example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const emailDocId = "em_alice_1234567890";
  const now = new Date(Date.now() - 2000);
  const futureExpiry = Date.now() + 30 * 86400000;

  // Non-existent doc get succeeds for signed-in user with email, fails for unauth
  await assertSucceeds(aliceDb.collection("vip_email_entitlements").doc(emailDocId).get());
  await assertFails(testEnv.unauthenticatedContext().firestore().collection("vip_email_entitlements").doc(emailDocId).get());

  // Regular user cannot create or list vip_email_entitlements
  await assertFails(
    aliceDb.collection("vip_email_entitlements").doc(emailDocId).set({
      userId: emailDocId,
      email: "alice@example.com",
      vipTier: "VIP_V3",
      vipExpiresAtMs: futureExpiry,
      vipActivationSource: "ADMIN_DIRECT",
      vipKeyCode: "",
      activatedByEmail: "alice@example.com",
      note: "Self attempt",
      updatedAtMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("vip_email_entitlements").get());

  // Admin creates VIP_V2 email entitlement for alice@example.com
  await assertSucceeds(
    adminDb.collection("vip_email_entitlements").doc(emailDocId).set({
      userId: emailDocId,
      email: "alice@example.com",
      vipTier: "VIP_V2",
      vipExpiresAtMs: futureExpiry,
      vipActivationSource: "ADMIN_DIRECT",
      vipKeyCode: "",
      activatedByEmail: "ommarwin20241998@gmail.com",
      note: "Direct Admin Activation by Email",
      updatedAtMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice (case-insensitive email) can read; Bob is denied; Admin can list & update
  await assertSucceeds(aliceDb.collection("vip_email_entitlements").doc(emailDocId).get());
  await assertFails(bobDb.collection("vip_email_entitlements").doc(emailDocId).get());
  await assertSucceeds(adminDb.collection("vip_email_entitlements").get());
  await assertSucceeds(
    adminDb.collection("vip_email_entitlements").doc(emailDocId).update({
      vipTier: "VIP_V3",
      vipExpiresAtMs: futureExpiry + 30 * 86400000,
      note: "Upgraded to VIP v3",
      updatedAtMs: Date.now() - 200,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("VIP Keys: repeat atomic key redemption updates existing vip_entitlements document", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_2", { email: "firechatmyanmar@gmail.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 5000);
  const key1 = "FC-V1-AAA1-BBB1";
  const key2 = "FC-V2-CCC2-DDD2";

  await assertSucceeds(
    adminDb.collection("vip_keys").doc(key1).set({
      code: key1,
      tier: "VIP_V1",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: 0,
      note: "First key",
      createdByEmail: "firechatmyanmar@gmail.com",
      createdAtMs: Date.now() - 5000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    adminDb.collection("vip_keys").doc(key2).set({
      code: key2,
      tier: "VIP_V2",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: 0,
      note: "Upgrade key",
      createdByEmail: "firechatmyanmar@gmail.com",
      createdAtMs: Date.now() - 4000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // First redemption (creates vip_entitlements doc)
  const t1 = new Date(Date.now() - 2000);
  const batch1 = aliceDb.batch();
  batch1.update(aliceDb.collection("vip_keys").doc(key1), {
    status: "REDEEMED",
    redeemedByUid: ALICE_UID,
    redeemedByEmail: "alice@example.com",
    redeemedAtMs: Date.now() - 2000,
    updatedAt: t1,
  });
  batch1.set(aliceDb.collection("vip_entitlements").doc(ALICE_UID), {
    userId: ALICE_UID,
    email: "alice@example.com",
    vipTier: "VIP_V1",
    vipExpiresAtMs: Date.now() + 30 * 86400000,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: key1,
    activatedByEmail: "firechatmyanmar@gmail.com",
    note: `Activated via key ${key1}`,
    updatedAtMs: Date.now() - 2000,
    createdAt: t1,
    updatedAt: t1,
  });
  await assertSucceeds(batch1.commit());

  // Second redemption (updates existing vip_entitlements doc, stacking/upgrading)
  const t2 = new Date(Date.now() - 500);
  const batch2 = aliceDb.batch();
  batch2.update(aliceDb.collection("vip_keys").doc(key2), {
    status: "REDEEMED",
    redeemedByUid: ALICE_UID,
    redeemedByEmail: "alice@example.com",
    redeemedAtMs: Date.now() - 500,
    updatedAt: t2,
  });
  batch2.set(aliceDb.collection("vip_entitlements").doc(ALICE_UID), {
    userId: ALICE_UID,
    email: "alice@example.com",
    vipTier: "VIP_V2",
    vipExpiresAtMs: Date.now() + 60 * 86400000,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: key2,
    activatedByEmail: "firechatmyanmar@gmail.com",
    note: `Activated via key ${key2}`,
    updatedAtMs: Date.now() - 500,
    createdAt: t1,
    updatedAt: t2,
  });
  await assertSucceeds(batch2.commit());
});

test("Hardening: unverified email denied for admin and email entitlements", async () => {
  const unverifiedAdminDb = testEnv
    .authenticatedContext("fake_admin", { email: "ommarwin20241998@gmail.com", email_verified: false })
    .firestore();
  const unverifiedAliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: false })
    .firestore();
  const verifiedAdminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    verifiedAdminDb.collection("vip_email_entitlements").doc("em_alice_uv").set({
      userId: "em_alice_uv",
      email: "alice@example.com",
      vipTier: "VIP_V1",
      vipExpiresAtMs: Date.now() + 30 * 86400000,
      vipActivationSource: "ADMIN_DIRECT",
      vipKeyCode: "",
      activatedByEmail: "ommarwin20241998@gmail.com",
      note: "Seeded",
      updatedAtMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unverified admin cannot list users or write admin_secrets
  await assertFails(unverifiedAdminDb.collection("users").get());
  await assertFails(unverifiedAdminDb.collection("shared_config").doc("admin_secrets").get());
  // Unverified Alice cannot read her own email entitlement doc
  await assertFails(unverifiedAliceDb.collection("vip_email_entitlements").doc("em_alice_uv").get());
});

test("Hardening: admin_secrets isolation and __telegram_bot_token rejected in studio_admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  // Reject __telegram_bot_token inside studio_admin
  await assertFails(
    adminDb.collection("shared_config").doc("studio_admin").set({
      enabledProviders: { GEMINI: true },
      defaultModelOverrides: { __telegram_bot_token: "123:secret" },
      sharedKeyPoolsJson: "{}",
      updatedByEmail: "ommarwin20241998@gmail.com",
      updatedAtMs: Date.now() - 1000,
      updatedAt: past,
    })
  );

  // Valid studio_admin write succeeds and regular signed-in user can read it
  await assertSucceeds(
    adminDb.collection("shared_config").doc("studio_admin").set({
      enabledProviders: { GEMINI: true },
      defaultModelOverrides: { GEMINI: "gemini-4-hydrogen" },
      sharedKeyPoolsJson: "{}",
      updatedByEmail: "ommarwin20241998@gmail.com",
      updatedAtMs: Date.now() - 1000,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("shared_config").doc("studio_admin").get());

  // Admin writes admin_secrets; regular user & unauthenticated cannot read or write it
  await assertSucceeds(
    adminDb.collection("shared_config").doc("admin_secrets").set({
      telegramBotToken: "999:admin_only_token",
      updatedByEmail: "ommarwin20241998@gmail.com",
      updatedAtMs: Date.now() - 1000,
      updatedAt: past,
    })
  );
  await assertSucceeds(adminDb.collection("shared_config").doc("admin_secrets").get());
  await assertFails(aliceDb.collection("shared_config").doc("admin_secrets").get());
  await assertFails(unauthDb.collection("shared_config").doc("admin_secrets").get());
  await assertFails(
    aliceDb.collection("shared_config").doc("admin_secrets").set({
      telegramBotToken: "evil",
      updatedByEmail: "ommarwin20241998@gmail.com",
      updatedAtMs: Date.now() - 1000,
      updatedAt: past,
    })
  );
});

test("Hardening: redeemed vip_keys hide redeemer PII from other users, spoofed reviewedByEmail denied, message createdAt immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 3000);
  const keyCode = "FC-V1-PII0-9999";

  // Seed ACTIVE key -> Bob can inspect nonexistent or ACTIVE key
  await assertSucceeds(
    adminDb.collection("vip_keys").doc(keyCode).set({
      code: keyCode,
      tier: "VIP_V1",
      durationDays: 30,
      status: "ACTIVE",
      expiresAtMs: 0,
      note: "PII test",
      createdByEmail: "ommarwin20241998@gmail.com",
      createdAtMs: Date.now() - 3000,
      redeemedByUid: "",
      redeemedByEmail: "",
      redeemedAtMs: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("vip_keys").doc(keyCode).get());
  await assertSucceeds(bobDb.collection("vip_keys").doc("FC-V1-NONE-0000").get());

  // Alice redeems atomically
  const t1 = new Date(Date.now() - 1000);
  const batch = aliceDb.batch();
  batch.update(aliceDb.collection("vip_keys").doc(keyCode), {
    status: "REDEEMED",
    redeemedByUid: ALICE_UID,
    redeemedByEmail: "alice@example.com",
    redeemedAtMs: Date.now() - 1000,
    updatedAt: t1,
  });
  batch.set(aliceDb.collection("vip_entitlements").doc(ALICE_UID), {
    userId: ALICE_UID,
    email: "alice@example.com",
    vipTier: "VIP_V1",
    vipExpiresAtMs: Date.now() + 30 * 86400000,
    vipActivationSource: "KEY_REDEMPTION",
    vipKeyCode: keyCode,
    activatedByEmail: "ommarwin20241998@gmail.com",
    note: "Redeemed",
    updatedAtMs: Date.now() - 1000,
    createdAt: t1,
    updatedAt: t1,
  });
  await assertSucceeds(batch.commit());

  // Alice (redeemer) & Admin can read redeemed key; Bob CANNOT (protects Alice's redeemedByEmail)
  await assertSucceeds(aliceDb.collection("vip_keys").doc(keyCode).get());
  await assertSucceeds(adminDb.collection("vip_keys").doc(keyCode).get());
  await assertFails(bobDb.collection("vip_keys").doc(keyCode).get());

  // Reject spoofed non-empty reviewedByEmail on payment request create
  await assertFails(
    aliceDb.collection("vip_payment_requests").doc("pay_spoof").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      requestedTier: "VIP_V1",
      amountMmk: 45000,
      paymentMethod: "KBZPay",
      transactionRef: "KBZ12345",
      receiptBase64: "",
      userNote: "",
      status: "PENDING",
      adminNote: "",
      reviewedByEmail: "ommarwin20241998@gmail.com",
      reviewedAtMs: 0,
      grantedDurationDays: 30,
      createdAtMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Message update preserves createdAt and rejects createdAt mutation
  const msgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions")
    .doc("sess_1")
    .collection("messages")
    .doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      sessionId: "sess_1",
      role: "MODEL",
      text: "Initial",
      attachmentType: "NONE",
      createdAt: past,
    })
  );
  await assertSucceeds(msgRef.update({ text: "Edited text" }));
  await assertFails(msgRef.update({ text: "Tampered", createdAt: new Date(Date.now() - 500) }));
});

test("VIP daily credit sync and receipt-only payment request validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: "ommarwin20241998@gmail.com", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 2000);

  // Admin grants VIP_V1 with 500 daily credits
  await assertSucceeds(
    adminDb.collection("vip_entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      vipTier: "VIP_V1",
      activatedAtMs: Date.now() - 1000,
      vipExpiresAtMs: Date.now() + 30 * 86400000,
      dailyCreditAllocation: 500,
      remainingCredits: 500,
      lastCreditResetDate: "2026-12-24",
      vipActivationSource: "ADMIN_DIRECT",
      vipKeyCode: "",
      activatedByEmail: "ommarwin20241998@gmail.com",
      note: "Activated VIP v1",
      updatedAtMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner can sync / consume remainingCredits & lastCreditResetDate within [0..dailyCreditAllocation]
  await assertSucceeds(
    aliceDb.collection("vip_entitlements").doc(ALICE_UID).update({
      remainingCredits: 499,
      lastCreditResetDate: "2026-12-25",
    })
  );

  // Owner CANNOT inflate remainingCredits above dailyCreditAllocation or escalate tier
  await assertFails(
    aliceDb.collection("vip_entitlements").doc(ALICE_UID).update({
      remainingCredits: 900,
      lastCreditResetDate: "2026-12-25",
    })
  );
  await assertFails(
    aliceDb.collection("vip_entitlements").doc(ALICE_UID).update({
      vipTier: "VIP_V3",
      remainingCredits: 1900,
      lastCreditResetDate: "2026-12-25",
    })
  );

  // Receipt-only payment request (empty transactionRef, non-empty receiptBase64 >= 20 chars) succeeds
  await assertSucceeds(
    aliceDb.collection("vip_payment_requests").doc("pay_receipt_only").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      requestedTier: "VIP_V1",
      amountMmk: 45000,
      paymentMethod: "KBZPay",
      transactionRef: "",
      receiptBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk",
      userNote: "",
      status: "PENDING",
      adminNote: "",
      reviewedByEmail: "",
      reviewedAtMs: 0,
      grantedDurationDays: 30,
      createdAtMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Empty both transactionRef and receiptBase64 must fail
  await assertFails(
    aliceDb.collection("vip_payment_requests").doc("pay_empty_both").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userName: "Alice",
      requestedTier: "VIP_V1",
      amountMmk: 45000,
      paymentMethod: "KBZPay",
      transactionRef: "",
      receiptBase64: "",
      userNote: "",
      status: "PENDING",
      adminNote: "",
      reviewedByEmail: "",
      reviewedAtMs: 0,
      grantedDurationDays: 30,
      createdAtMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );
});


