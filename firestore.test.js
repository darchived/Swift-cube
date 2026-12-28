const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_swift_1";
const BOB_UID = "bob_swift_2";
const DB_ID = "ai-studio-android-swiftcub-0a70c02d-3eec-4480-ac20-3697b3301d41";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated users are denied all access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  const ts = pastTime();
  await assertFails(unauthDb.collection("usernames").doc("cuber1").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("solves").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("solves").doc("s1").set({
      eventId: "333",
      sessionKey: "main_333",
      rawTimeMs: 12340,
      penalty: "ok",
      scramble: "R U R' U'",
      timestampMs: Date.now(),
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Atomic username reservation + user profile creation enforces ownership and uniqueness", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DB_ID);
  const ts = pastTime();

  // Profile creation without username reservation must fail (existsAfter gate)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice_1",
      usernameLower: "alice_1",
      displayName: "Alice",
      email: "alice@example.com",
      emailVerified: true,
      languageCode: "en",
      preferredEvent: "333",
      preferredMethod: "CFOP",
      themeMode: "system",
      provider: "GOOGLE",
      notificationsEnabled: true,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Batch reserve username + create profile succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("usernames").doc("alice_1"), {
    uid: ALICE_UID,
    username: "Alice_1",
    createdAt: ts,
  });
  batch.set(aliceDb.collection("users").doc(ALICE_UID), {
    userId: ALICE_UID,
    username: "Alice_1",
    usernameLower: "alice_1",
    displayName: "Alice",
    email: "alice@example.com",
    emailVerified: true,
    languageCode: "en",
    preferredEvent: "333",
    preferredMethod: "CFOP",
    themeMode: "system",
    provider: "GOOGLE",
    notificationsEnabled: true,
    lastActiveAt: ts,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Bob can check username existence (get) without reading Alice's profile/email
  await assertSucceeds(bobDb.collection("usernames").doc("alice_1").get());
  await assertFails(bobDb.collection("usernames").get()); // list blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get()); // PII blocked
  await assertFails(bobDb.collection("users").get()); // list blocked

  // Bob cannot hijack or delete Alice's username
  await assertFails(
    bobDb.collection("usernames").doc("alice_1").delete()
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Cuber",
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Cuber",
      updatedAt: pastTime(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("User-scoped sessions, solves, snapshots, and assistant messages enforce isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DB_ID);
  const ts = pastTime(5000);

  // Create session & solve
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      name: "3x3 Main",
      eventId: "333",
      createdAtMs: 1700000000000,
      defaultSession: true,
      deleted: false,
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").set({
      eventId: "333",
      sessionKey: "sess_1",
      rawTimeMs: 11420,
      penalty: "ok",
      scramble: "R U R' U' F2 D",
      timestampMs: 1700000005000,
      note: "smooth cross",
      deleted: false,
      clientUpdatedAtMs: 1700000005000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Extra @DocumentId 'id' field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_bad").set({
      id: "solve_bad",
      eventId: "333",
      sessionKey: "sess_1",
      rawTimeMs: 11420,
      penalty: "ok",
      scramble: "R U",
      timestampMs: 1700000005000,
      deleted: false,
      clientUpdatedAtMs: 1700000005000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update solve preserves createdAt & eventId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").update({
      penalty: "plus_two",
      clientUpdatedAtMs: 1700000009000,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").update({
      eventId: "222",
      updatedAt: pastTime(500),
    })
  );

  // Owner list succeeds on empty & non-empty subcollections
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("solves").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("snapshots").get());

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("solves").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").update({
      note: "hacked",
      updatedAt: pastTime(500),
    })
  );

  // Module snapshot validation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("snapshots").doc("timer_settings").set({
      moduleKey: "timer_settings",
      schemaVersion: 1,
      clientUpdatedAtMs: 1700000010000,
      data: { inspectionEnabled: true, precision: "CENTISECONDS" },
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("snapshots").doc("invalid_key").set({
      moduleKey: "invalid_key",
      schemaVersion: 1,
      clientUpdatedAtMs: 1700000010000,
      data: {},
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Assistant messages
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("assistant_messages").doc("msg_1").set({
      role: "user",
      text: "Explain why F R U R' U' F' works.",
      timestampMs: 1700000012000,
      offlineReply: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Assistant daily usage increment enforced to +1 and capped at maxDailyLimit (<= 30)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-25").set({
      dateKey: "2026-12-25",
      requestCount: 1,
      maxDailyLimit: 30,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-25").update({
      requestCount: 2,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-25").update({
      requestCount: 10,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-25").update({
      requestCount: 0,
      updatedAt: pastTime(500),
    })
  );
  // Cost protection: cannot inflate maxDailyLimit beyond 30
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-26").set({
      dateKey: "2026-12-26",
      requestCount: 1,
      maxDailyLimit: 500,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Cross-user assistant message & snapshot reads denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("assistant_messages").doc("msg_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("snapshots").doc("timer_settings").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-25").get());
});

test("Username swap atomicity, collision rejection, soft-delete, and daily AI cap boundary", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DB_ID);
  const ts = pastTime(5000);

  // Alice creates profile with @Alice_1
  const initBatch = aliceDb.batch();
  initBatch.set(aliceDb.collection("usernames").doc("alice_1"), {
    uid: ALICE_UID,
    username: "Alice_1",
    createdAt: ts,
  });
  initBatch.set(aliceDb.collection("users").doc(ALICE_UID), {
    userId: ALICE_UID,
    username: "Alice_1",
    usernameLower: "alice_1",
    displayName: "Alice",
    email: "alice@example.com",
    emailVerified: true,
    provider: "GOOGLE",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(initBatch.commit());

  // Bob cannot claim @alice_1 (collision denied)
  await assertFails(
    bobDb.collection("usernames").doc("alice_1").set({
      uid: BOB_UID,
      username: "ALICE_1",
      createdAt: ts,
    })
  );

  // Alice atomically swaps @Alice_1 -> @Alice_2
  const swapBatch = aliceDb.batch();
  swapBatch.set(aliceDb.collection("usernames").doc("alice_2"), {
    uid: ALICE_UID,
    username: "Alice_2",
    createdAt: pastTime(500),
  });
  swapBatch.delete(aliceDb.collection("usernames").doc("alice_1"));
  swapBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    username: "Alice_2",
    usernameLower: "alice_2",
    updatedAt: pastTime(500),
  });
  await assertSucceeds(swapBatch.commit());

  // Old username @alice_1 is released; Bob can now claim it
  await assertSucceeds(
    bobDb.collection("usernames").doc("alice_1").set({
      uid: BOB_UID,
      username: "Alice_1",
      createdAt: pastTime(200),
    })
  );

  // Soft-delete tombstone on session succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_sd").set({
      name: "Temp",
      eventId: "333",
      createdAtMs: 1700000000000,
      defaultSession: false,
      deleted: false,
      clientUpdatedAtMs: 1700000000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_sd").update({
      deleted: true,
      clientUpdatedAtMs: 1700000002000,
      updatedAt: pastTime(200),
    })
  );

  // Daily AI cap boundary: maxDailyLimit=2 allows 1->2, blocks 2->3
  const usageRef = aliceDb.collection("users").doc(ALICE_UID).collection("assistant_usage").doc("2026-12-27");
  await assertSucceeds(usageRef.set({
    dateKey: "2026-12-27",
    requestCount: 1,
    maxDailyLimit: 2,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(usageRef.update({ requestCount: 2, updatedAt: pastTime(300) }));
  await assertFails(usageRef.update({ requestCount: 3, updatedAt: pastTime(100) }));
});

test("Community profiles and posts enforce signed-in reads and strict owner writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DB_ID);
  const ts = pastTime(3000);

  // Unauthenticated blocked
  await assertFails(unauthDb.collection("community_profiles").get());
  await assertFails(unauthDb.collection("community_posts").get());

  // Alice creates her own community profile
  await assertSucceeds(
    aliceDb.collection("community_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice_1",
      displayName: "Alice",
      bio: "Desk mode front-cam grinder",
      mainEvent: "3×3×3",
      roles: ["sub15", "auto_track_pro"],
      customRole: "Front-Cam Ace",
      bestSingleMs: 9450,
      bestAo5Ms: 11200,
      bestAo12Ms: 11850,
      autoTrackPbMs: 10120,
      totalSolves: 42,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read community profiles, cannot overwrite Alice's
  await assertSucceeds(bobDb.collection("community_profiles").get());
  await assertFails(
    bobDb.collection("community_profiles").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastTime(500),
    })
  );

  // Alice creates a community post; Bob can read it, cannot delete it
  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorUid: ALICE_UID,
      authorUsername: "Alice_1",
      authorDisplayName: "Alice",
      authorRoles: ["sub15"],
      eventLabel: "Auto Track AR",
      message: "New front-cam PB!",
      resultLabel: "9.45",
      scramble: "R U R' U'",
      timestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("community_posts").get());
  await assertFails(bobDb.collection("community_posts").doc("post_1").delete());
  await assertSucceeds(aliceDb.collection("community_posts").doc("post_1").delete());
});

test("Founder allowlist lock, immutable headerTag, and World Chat moderation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore(DB_ID);
  const founderDb = testEnv.authenticatedContext("founder_st3rlight", { email: "goiled112@gmail.com", email_verified: true }).firestore(DB_ID);
  const unverifiedFounderDb = testEnv.authenticatedContext("fake_founder", { email: "goiled112@gmail.com", email_verified: false }).firestore(DB_ID);
  const ts = pastTime(3000);

  // Regular user cannot self-assign founder/admin/mod/swift_ai
  await assertFails(
    aliceDb.collection("community_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice",
      displayName: "Alice",
      mainEvent: "3×3×3",
      roles: ["founder"],
      bestSingleMs: 12000,
      bestAo5Ms: 0,
      bestAo12Ms: 0,
      autoTrackPbMs: 0,
      totalSolves: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    unverifiedFounderDb.collection("community_profiles").doc("fake_founder").set({
      userId: "fake_founder",
      username: "faker",
      displayName: "Faker",
      mainEvent: "3×3×3",
      roles: ["founder"],
      bestSingleMs: 0,
      bestAo5Ms: 0,
      bestAo12Ms: 0,
      autoTrackPbMs: 0,
      totalSolves: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Verified founder can create profile with founder role and locked headerTag
  await assertSucceeds(
    founderDb.collection("community_profiles").doc("founder_st3rlight").set({
      userId: "founder_st3rlight",
      username: "st3rlight",
      displayName: "st3rlight",
      headerTag: "FOUNDER · ST3RLIGHT",
      mainEvent: "3×3×3",
      roles: ["founder"],
      bestSingleMs: 0,
      bestAo5Ms: 0,
      bestAo12Ms: 0,
      autoTrackPbMs: 0,
      totalSolves: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Permanent headerTag cannot be changed once set
  await assertFails(
    founderDb.collection("community_profiles").doc("founder_st3rlight").update({
      headerTag: "DIFFERENT HEADER",
      updatedAt: pastTime(500),
    })
  );

  // World Chat access control
  await assertFails(unauthDb.collection("world_chat").get());
  await assertFails(
    aliceDb.collection("world_chat").doc("spoof_founder").set({
      senderUid: ALICE_UID,
      senderUsername: "alice",
      senderDisplayName: "Alice",
      senderRoles: ["founder"],
      text: "Im fake founder",
      aiMessage: false,
      timestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("world_chat").doc("msg_alice").set({
      senderUid: ALICE_UID,
      senderUsername: "alice",
      senderDisplayName: "Alice",
      senderRoles: ["sub_15"],
      text: "Hey world chat @swift",
      aiMessage: false,
      timestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("world_chat").doc("msg_swift").set({
      senderUid: ALICE_UID,
      senderUsername: "swift_ai",
      senderDisplayName: "Swift AI",
      senderRoles: ["swift_ai"],
      text: "Keep your cross solved in under 8 moves!",
      aiMessage: true,
      replyTag: "gemini-live",
      timestampMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("world_chat").doc("msg_alice").delete());
  await assertSucceeds(founderDb.collection("world_chat").doc("msg_alice").delete());
});

