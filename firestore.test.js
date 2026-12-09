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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validUserProfile(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    handle: "@alice_vibes",
    displayName: "Alice",
    bio: "Creating short loops",
    followersCount: 0,
    followingCount: 0,
    totalLikesCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validReel(uid, visibility = "public") {
  const ts = pastDate();
  return {
    userId: uid,
    creatorHandle: "@alice_vibes",
    creatorName: "Alice",
    videoUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
    caption: "Neon night shot #vibe",
    soundTitle: "Midnight Synthwave",
    hashtags: ["#vibe"],
    accentColorHex: "#FF2D55",
    visibility,
    likesCount: 0,
    commentsCount: 0,
    bookmarksCount: 0,
    sharesCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write profiles, reels, or engagement collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("reels").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("reels").doc("reel_1").set(validReel(ALICE_UID)));
});

test("UserProfile: owner can create and partially update; cross-user mutation and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Studio",
      handle: "@alice_studio",
      bio: "New bio",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject Bob updating Alice's profile
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Reels: owner create, aligned queries succeed; unfiltered list, @DocumentId leak, and private cross-user read fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid public & private reels
  await assertSucceeds(aliceDb.collection("reels").doc("reel_pub").set(validReel(ALICE_UID, "public")));
  await assertSucceeds(aliceDb.collection("reels").doc("reel_priv").set(validReel(ALICE_UID, "private")));

  // Reject payload containing @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("reels").doc("reel_bad_id").set({
      ...validReel(ALICE_UID, "public"),
      id: "reel_bad_id",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("reels").doc("reel_future").set({
      ...validReel(ALICE_UID, "public"),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Aligned public query succeeds
  await assertSucceeds(bobDb.collection("reels").where("visibility", "==", "public").get());
  // Aligned owner query succeeds
  await assertSucceeds(aliceDb.collection("reels").where("userId", "==", ALICE_UID).get());
  // Unfiltered list fails
  await assertFails(bobDb.collection("reels").get());
  // Bob cannot get or edit Alice's private reel
  await assertFails(bobDb.collection("reels").doc("reel_priv").get());
  await assertFails(
    bobDb.collection("reels").doc("reel_pub").update({
      caption: "Hijacked caption",
      updatedAt: pastDate(500),
    })
  );
  // Bob cannot delete Alice's reel
  await assertFails(bobDb.collection("reels").doc("reel_pub").delete());
});

test("Engagement counters and subcollections: bounded +1/-1 updates and owner-isolated likes/saves/follows", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("reels").doc("reel_1").set(validReel(ALICE_UID, "public")));

  // Bob likes Alice's public reel (+1) and saves ref under users/BOB_UID/liked_reels/reel_1
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("liked_reels").doc("reel_1").set({
      userId: BOB_UID,
      targetId: "reel_1",
      targetHandle: "@alice_vibes",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Reject arbitrary counter inflation (+500)
  await assertFails(
    bobDb.collection("reels").doc("reel_1").update({
      likesCount: 500,
      updatedAt: pastDate(500),
    })
  );

  // Reject Bob writing into Alice's liked_reels
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("liked_reels").doc("reel_1").set({
      userId: ALICE_UID,
      targetId: "reel_1",
      createdAt: pastDate(500),
    })
  );
});

test("Comments: public reel comment creation, aligned query, and author-only deletion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("reels").doc("reel_c").set(validReel(ALICE_UID, "public")));

  await assertSucceeds(
    bobDb.collection("reels").doc("reel_c").collection("comments").doc("c1").set({
      userId: BOB_UID,
      authorHandle: "@bob",
      reelVisibility: "public",
      text: "Clean edit!",
      createdAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("reels")
      .doc("reel_c")
      .collection("comments")
      .where("reelVisibility", "==", "public")
      .get()
  );

  // Alice cannot delete Bob's comment
  await assertFails(aliceDb.collection("reels").doc("reel_c").collection("comments").doc("c1").delete());
  // Bob can delete his own comment
  await assertSucceeds(bobDb.collection("reels").doc("reel_c").collection("comments").doc("c1").delete());
});
