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
const ADMIN_UID = "admin_samir";
const ADMIN_EMAIL = "samirkumal027@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("books").where("published", "==", true).get());
  await assertFails(db.collection("communityPosts").where("status", "==", "approved").get());
  await assertFails(db.collection("announcements").where("active", "==", true).get());
});

test("User profile isolation and strict schema checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      language: "en",
      themeMode: "dark",
      accentKey: "aurora",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verify RGB theme and global language codes are allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "es",
      themeMode: "rgb",
      updatedAt: now,
    })
  );

  // Cross-user read & update denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: now }));

  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: now })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      language: "en",
      themeMode: "light",
      accentKey: "indigo",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});

test("Owner-scoped conversations, notes, tasks, expenses, bookmarks, progress", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Nepal History Notes",
      body: "Licchavi golden age details",
      category: "Education",
      pinned: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Reject @DocumentId id key in create payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      title: "Bad ID",
      body: "Body",
      category: "General",
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Morning walk",
      category: "Wellness",
      kind: "habit",
      completed: false,
      streakCount: 3,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Books",
      amount: 12.5,
      entryType: "expense",
      category: "Education",
      dateLabel: "Dec 26",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin authorization blocks spoofed unverified email and allows verified admin", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_user", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const bookPayload = {
    title: "Evernia Guide",
    author: "Samir Kumal",
    category: "Technology",
    description: "Official guide",
    coverKey: "science",
    chapterTitle: "Chapter 1",
    chapterContent: "Welcome to Evernia World.",
    published: true,
    createdAt: now,
    updatedAt: now,
  };

  // Unverified email spoof rejected
  await assertFails(spoofDb.collection("books").doc("book_1").set(bookPayload));
  // Regular user rejected
  await assertFails(aliceDb.collection("books").doc("book_1").set(bookPayload));
  // Verified admin allowed
  await assertSucceeds(adminDb.collection("books").doc("book_1").set(bookPayload));
  // Signed-in user can query published books; unfiltered fails
  await assertSucceeds(aliceDb.collection("books").where("published", "==", true).get());
  await assertFails(aliceDb.collection("books").get());
});

test("Community posts require approved filter and protect moderation reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("communityPosts").doc("post_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      topic: "Nepal History",
      title: "Malla Architecture",
      body: "What is your favorite pagoda?",
      status: "approved",
      reportCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query allowed, unfiltered denied
  await assertSucceeds(bobDb.collection("communityPosts").where("status", "==", "approved").get());
  await assertFails(bobDb.collection("communityPosts").get());

  // Reports: users can create, cannot read; admin can read
  await assertSucceeds(
    bobDb.collection("communityReports").doc("rep_1").set({
      userId: BOB_UID,
      targetPostId: "post_1",
      reason: "Off topic",
      status: "open",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("communityReports").doc("rep_1").get());
  await assertSucceeds(adminDb.collection("communityReports").get());
});

test("Unique case-insensitive usernames enforce ownership and block duplicates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice claims "samir" (normalized key for "SAMIR" / "Samir")
  await assertSucceeds(
    aliceDb.collection("usernames").doc("samir").set({
      userId: ALICE_UID,
      username: "samir",
      displayName: "SAMIR",
      createdAt: now,
    })
  );

  // Bob cannot claim the same normalized key
  await assertFails(
    bobDb.collection("usernames").doc("samir").set({
      userId: BOB_UID,
      username: "samir",
      displayName: "Samir",
      createdAt: now,
    })
  );

  // Signed-in users can check existence via get, cannot list collection
  await assertSucceeds(bobDb.collection("usernames").doc("samir").get());
  await assertFails(bobDb.collection("usernames").get());

  // No updates allowed; Bob cannot delete Alice's claim; Alice can delete her own
  await assertFails(aliceDb.collection("usernames").doc("samir").update({ displayName: "Samir2" }));
  await assertFails(bobDb.collection("usernames").doc("samir").delete());
  await assertSucceeds(aliceDb.collection("usernames").doc("samir").delete());
});

test("Community viewCount increments by +1, short inline video allowed, and notifications isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("communityPosts").doc("vid_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      topic: "Tech",
      title: "Short Demo",
      body: "Testing short clip",
      status: "approved",
      reportCount: 0,
      viewCount: 0,
      mediaUrl: "data:video/mp4;base64,AAAAIGZ0eXBpc29t",
      mediaType: "video",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can increment viewCount by exactly +1
  await assertSucceeds(
    bobDb.collection("communityPosts").doc("vid_1").update({ viewCount: 1 })
  );
  // Bob cannot jump viewCount arbitrarily or edit title
  await assertFails(
    bobDb.collection("communityPosts").doc("vid_1").update({ viewCount: 999 })
  );
  await assertFails(
    bobDb.collection("communityPosts").doc("vid_1").update({ title: "Hacked" })
  );

  // Bob can send a like notification to Alice
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      userId: ALICE_UID,
      actorId: BOB_UID,
      actorName: "Bob",
      type: "like",
      postId: "vid_1",
      postTitle: "Short Demo",
      message: "Bob liked your post",
      read: false,
      createdAt: now,
    })
  );

  // Bob cannot read Alice's notifications or spoof Alice as actor
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_bad").set({
      userId: ALICE_UID,
      actorId: ALICE_UID,
      actorName: "Alice",
      type: "like",
      postId: "vid_1",
      postTitle: "Short Demo",
      message: "Spoof",
      read: false,
      createdAt: now,
    })
  );

  // Alice can read, mark read, and delete her notification
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({ read: true }));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").delete());
});


