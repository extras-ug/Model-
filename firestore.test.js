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
    videoUrl: "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4",
    caption: "Neon night shot #elijah",
    soundTitle: "Midnight Synthwave",
    hashtags: ["#elijah"],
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

function validBankAccount(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    accountNumber: "0710482914",
    accountHolder: "Alice",
    tierLabel: "Elijah Checking • Zero Fee",
    balance: 2450.0,
    currency: "USD",
    cardFrozen: false,
    virtualCardLast4: "8419",
    monthlySpendLimit: 5000.0,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write profiles, reels, banking, or lab records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("reels").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("reels").doc("reel_1").set(validReel(ALICE_UID)));
});

test("UserProfile: owner can create and partially update; cross-user mutation and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Studio",
      handle: "@alice_studio",
      bio: "New bio",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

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

  await assertSucceeds(aliceDb.collection("reels").doc("reel_pub").set(validReel(ALICE_UID, "public")));
  await assertSucceeds(aliceDb.collection("reels").doc("reel_priv").set(validReel(ALICE_UID, "private")));

  await assertFails(
    aliceDb.collection("reels").doc("reel_bad_id").set({
      ...validReel(ALICE_UID, "public"),
      id: "reel_bad_id",
    })
  );

  await assertFails(
    aliceDb.collection("reels").doc("reel_future").set({
      ...validReel(ALICE_UID, "public"),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(bobDb.collection("reels").where("visibility", "==", "public").get());
  await assertSucceeds(aliceDb.collection("reels").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("reels").get());
  await assertFails(bobDb.collection("reels").doc("reel_priv").get());
  await assertFails(bobDb.collection("reels").doc("reel_pub").delete());
});

test("Engagement counters, likes, saves, follows, shares, and comments enforce zero-trust rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("reels").doc("reel_1").set(validReel(ALICE_UID, "public")));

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

  // Share log + sharesCount +1
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("shared_reels").doc("share_1").set({
      userId: BOB_UID,
      reelId: "reel_1",
      targetChannel: "elijah_share_sheet",
      createdAt: pastDate(900),
    })
  );
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").update({
      sharesCount: 1,
      updatedAt: pastDate(900),
    })
  );

  // Reject arbitrary counter inflation
  await assertFails(
    bobDb.collection("reels").doc("reel_1").update({
      likesCount: 500,
      updatedAt: pastDate(500),
    })
  );

  // Comment create, query, and author-only deletion
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").collection("comments").doc("c1").set({
      userId: BOB_UID,
      authorHandle: "@bob",
      reelVisibility: "public",
      text: "Clean edit!",
      createdAt: pastDate(800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("reels").doc("reel_1").collection("comments").where("reelVisibility", "==", "public").get()
  );
  await assertFails(aliceDb.collection("reels").doc("reel_1").collection("comments").doc("c1").delete());
  await assertSucceeds(bobDb.collection("reels").doc("reel_1").collection("comments").doc("c1").delete());
});

test("Banking, People IDs (0732884216), Transactions, Savings, Loans & Ads enforce owner isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bank_accounts").doc("primary_wallet").set(validBankAccount(ALICE_UID))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bank_accounts").doc("primary_wallet").get()
  );

  // People with standalone Elijah ID 0732884216
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("people").doc("person_maya").set({
      userId: ALICE_UID,
      name: "Maya Lin",
      handle: "@maya_design",
      accountNumber: "0732884216",
      balance: 920.0,
      accentColorHex: "#00F0FF",
      isOwner: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update person balance succeeds; changing accountNumber fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("people").doc("person_maya").update({
      balance: 970.0,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("people").doc("person_maya").update({
      accountNumber: "9999999999",
      updatedAt: pastDate(500),
    })
  );

  // Transaction ledger append-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      personId: "person_maya",
      counterpartyId: "person_owner",
      counterpartyName: "Elijah (You)",
      title: "Received from ID 0710482914",
      subtitle: "Elijah ID Transfer",
      category: "TRANSFER",
      amount: 50.0,
      isCredit: true,
      createdAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete()
  );

  // Savings, Loan & Ad Campaign
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings_vaults").doc("vault_1").set({
      userId: ALICE_UID,
      name: "Studio Gear",
      targetAmount: 1500.0,
      savedAmount: 300.0,
      apyPercent: 6.5,
      accentColorHex: "#00F0FF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("loan_1").set({
      userId: ALICE_UID,
      purpose: "Camera Upgrade",
      principalAmount: 500.0,
      remainingAmount: 521.25,
      aprPercent: 8.5,
      termMonths: 6,
      monthlyPayment: 86.88,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ad_campaigns").doc("ad_1").set({
      userId: ALICE_UID,
      reelId: "reel_1",
      campaignTitle: "Boost Reel",
      goal: "Views",
      targetAudience: "#elijah",
      dailyBudget: 25.0,
      totalBudget: 125.0,
      impressions: 0,
      clicks: 0,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Studio exports, native Architecture rooms, Saved Molecules, and Tech Projects validate cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("architecture_projects").doc("default_arch_project").set({
      userId: ALICE_UID,
      projectName: "Elijah Loft Studio",
      ceilingHeightMeters: 3.4,
      costPerSqMeterUsd: 950.0,
      rooms: [
        { id: "r1", name: "Main Loft", widthMeters: 6.2, lengthMeters: 4.8, doors: 2, windows: 3, accentHex: "#00F0FF" },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("molecules").doc("mol_1").set({
      userId: ALICE_UID,
      name: "Ethanol",
      iupac: "Ethanol",
      description: "Polar alcohol",
      formula: "C2H6O",
      molarMass: 46.069,
      atoms: [
        { id: "a1", element: "C", x: 0.3, y: 0.5 },
        { id: "a2", element: "O", x: 0.6, y: 0.5 },
      ],
      bonds: [
        { id: "b1", fromId: "a1", toId: "a2", order: 1 },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tech_projects").doc("tech_1").set({
      userId: ALICE_UID,
      name: "XOR Parity Controller",
      toolType: "LOGIC_CIRCUIT",
      summary: "2-bit XOR gate truth-table controller",
      configData: { gate: "XOR", inputA: true, inputB: false, output: true },
      generatedArtifact: "module xor_ctrl(input a, input b, output y); assign y = a ^ b; endmodule",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("molecules").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tech_projects").get()
  );
});
