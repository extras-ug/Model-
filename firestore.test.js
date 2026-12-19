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
const TREASURY_ID = "elijah_treasury";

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

function validTreasuryWallet() {
  const ts = pastDate();
  return {
    ownerUid: "ELIJAH_TREASURY",
    accountNumber: "0700000001",
    name: "Elijah Central Treasury",
    handle: "@elijah_treasury",
    tierLabel: "Elijah Treasury • Reserve Bank",
    balance: 1000000.0,
    currency: "USD",
    isTreasury: true,
    cardFrozen: false,
    virtualCardLast4: "0001",
    monthlySpendLimit: 25000.0,
    accentColorHex: "#F59E0B",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validUserWallet(uid, acctNum = "0710482914", name = "Alice", balance = 0.0) {
  const ts = pastDate();
  return {
    ownerUid: uid,
    accountNumber: acctNum,
    name,
    handle: `@${name.toLowerCase()}`,
    tierLabel: "Elijah Checking • Zero Fee",
    balance,
    currency: "USD",
    isTreasury: false,
    cardFrozen: false,
    virtualCardLast4: acctNum.slice(-4),
    monthlySpendLimit: 5000.0,
    accentColorHex: "#FF2D55",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write profiles, reels, wallets, ledger, or catalogs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("wallet_accounts").get());
  await assertFails(unauthDb.collection("ledger_transactions").get());
  await assertFails(unauthDb.collection("app_sounds").get());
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
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Reels, likes, saves, shares & comments enforce zero-trust rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("reels").doc("reel_pub").set(validReel(ALICE_UID, "public")));
  await assertSucceeds(aliceDb.collection("reels").doc("reel_priv").set(validReel(ALICE_UID, "private")));

  await assertSucceeds(bobDb.collection("reels").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("reels").doc("reel_priv").get());

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("liked_reels").doc("reel_pub").set({
      userId: BOB_UID,
      targetId: "reel_pub",
      targetHandle: "@alice_vibes",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_pub").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("reels").doc("reel_pub").update({
      likesCount: 500,
      updatedAt: pastDate(500),
    })
  );
});

test("Real Treasury & Cross-User P2P Wallets: users start at 0, Treasury disburses, P2P credits only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Initialize single shared Treasury account
  await assertSucceeds(aliceDb.collection("wallet_accounts").doc(TREASURY_ID).set(validTreasuryWallet()));

  // User wallet creation MUST start at 0 (cannot print free money out of thin air)
  await assertFails(aliceDb.collection("wallet_accounts").doc(ALICE_UID).set(validUserWallet(ALICE_UID, "0712884216", "Alice", 500.0)));
  await assertSucceeds(aliceDb.collection("wallet_accounts").doc(ALICE_UID).set(validUserWallet(ALICE_UID, "0712884216", "Alice", 0.0)));
  await assertSucceeds(bobDb.collection("wallet_accounts").doc(BOB_UID).set(validUserWallet(BOB_UID, "0741902834", "Bob", 0.0)));

  // Treasury disburses $100 to Alice
  await assertSucceeds(
    aliceDb.collection("wallet_accounts").doc(TREASURY_ID).update({
      balance: 999900.0,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("wallet_accounts").doc(ALICE_UID).update({
      balance: 100.0,
      updatedAt: pastDate(1000),
    })
  );

  // Alice sends $40 to Bob -> debit own wallet + strictly credit Bob's wallet
  await assertSucceeds(
    aliceDb.collection("wallet_accounts").doc(ALICE_UID).update({
      balance: 60.0,
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("wallet_accounts").doc(BOB_UID).update({
      balance: 40.0,
      updatedAt: pastDate(800),
    })
  );

  // Bob CANNOT debit Alice's wallet (stealing blocked)
  await assertFails(
    bobDb.collection("wallet_accounts").doc(ALICE_UID).update({
      balance: 10.0,
      updatedAt: pastDate(500),
    })
  );

  // Treasury accountNumber & ownerUid cannot be hijacked
  await assertFails(
    bobDb.collection("wallet_accounts").doc(TREASURY_ID).update({
      accountNumber: "0799999999",
      updatedAt: pastDate(500),
    })
  );

  // Shared immutable ledger visible ONLY to participants
  await assertSucceeds(
    aliceDb.collection("ledger_transactions").doc("tx_p2p_1").set({
      fromAccountId: ALICE_UID,
      toAccountId: BOB_UID,
      fromAccountNumber: "0732884216",
      toAccountNumber: "0741902834",
      fromName: "Alice",
      toName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      title: "Transfer to Bob",
      subtitle: "Elijah ID 0741902834",
      category: "TRANSFER",
      amount: 40.0,
      createdAt: pastDate(700),
    })
  );
  await assertSucceeds(
    bobDb.collection("ledger_transactions").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(aliceDb.collection("ledger_transactions").doc("tx_p2p_1").delete());
});

test("Firestore reference catalogs (sounds, clips, hashtags, chemistry, studio) allow signed-in read & seed create", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("app_sounds").doc("sound_0").set({
      title: "Midnight Synthwave",
      artist: "KAIRO • Original",
      bpm: 118,
      accentHex: "#FF2D55",
      order: 0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("app_hashtags").doc("tag_0").set({
      tag: "#elijah",
      order: 0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("science_elements").doc("C").set({
      symbol: "C",
      name: "Carbon",
      atomicNumber: 6,
      atomicMass: 12.011,
      maxValence: 4,
      electronegativity: 2.55,
      colorHex: "#64748B",
      category: "Nonmetal",
      order: 0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("studio_presets").doc("default").set({
      psPresets: ["Original", "Neon Cyber"],
      premiereAspectRatios: ["9:16 Reel"],
      premiereLuts: ["Obsidian Contrast"],
      auditionEqPresets: ["Podcast Crisp"],
      defaultArchitectureRooms: [{ id: "room_1", name: "Main Shoot Loft", widthMeters: 6.2, lengthMeters: 4.8, doors: 2, windows: 3, accentHex: "#00F0FF" }],
    })
  );

  await assertSucceeds(bobDb.collection("app_sounds").get());
  await assertSucceeds(bobDb.collection("science_elements").get());
  await assertFails(bobDb.collection("app_sounds").doc("sound_0").delete());
});

test("Realtime chat media messages and media_chunks enforce participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const participants = [ALICE_UID, BOB_UID];
  const ts = pastDate();

  // Before conversation exists: direct get fails under zero-trust rules,
  // while participant-scoped query succeeds (used by getOrCreateConversation).
  await assertFails(aliceDb.collection("conversations").doc(convId).get());
  await assertSucceeds(
    aliceDb.collection("conversations")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantUids: participants,
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantHandles: { [ALICE_UID]: "@alice", [BOB_UID]: "@bob" },
      lastMessage: "Voice note",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: ts,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice uploads a media chunk and audio message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_chunks").doc("msg_1_0").set({
      messageId: "msg_1",
      chunkIndex: 0,
      participantUids: participants,
      senderId: ALICE_UID,
      data: "AAAAIGZ0eXBNNEEg",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      conversationId: convId,
      participantUids: participants,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "🎤 Voice note (0:06)",
      messageType: "AUDIO",
      mediaName: "voice_note.m4a",
      mediaMimeType: "audio/mp4",
      mediaSizeBytes: 12000,
      mediaDurationMs: 6000,
      mediaUrl: "",
      mediaChunkCount: 1,
      replyToText: "",
      readBy: [ALICE_UID],
      createdAt: ts,
    })
  );

  // Invalid messageType denied
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_bad").set({
      conversationId: convId,
      participantUids: participants,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Bad type",
      messageType: "EXEC",
      readBy: [ALICE_UID],
      createdAt: ts,
    })
  );

  // Bob (participant) can read chunk and message
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("media_chunks")
      .where("participantUids", "array-contains", BOB_UID)
      .where("messageId", "==", "msg_1")
      .get()
  );

  // Outsider Charlie cannot read or write chunks
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("media_chunks").doc("msg_1_0").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("media_chunks").doc("msg_x_0").set({
      messageId: "msg_x",
      chunkIndex: 0,
      participantUids: [ALICE_UID, "charlie_789"],
      senderId: "charlie_789",
      data: "AAAA",
      createdAt: ts,
    })
  );

  // Bob cannot delete Alice's chunk, Alice can
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("media_chunks").doc("msg_1_0").delete()
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_chunks").doc("msg_1_0").delete()
  );
});

test("Realtime audio/video calls and call_clips enforce participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const callId = "call_test_1";
  const participants = [ALICE_UID, BOB_UID];
  const ts = pastDate();

  // Alice starts a ringing video call to Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      conversationId: `${ALICE_UID}_${BOB_UID}`,
      callType: "VIDEO",
      status: "RINGING",
      callerUid: ALICE_UID,
      callerName: "Alice",
      callerHandle: "@alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      calleeHandle: "@bob",
      participantUids: participants,
      callerMuted: false,
      calleeMuted: false,
      callerVideoOn: true,
      calleeVideoOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Outsider Charlie cannot read or answer the call
  await assertFails(charlieDb.collection("calls").doc(callId).get());
  await assertFails(charlieDb.collection("calls").doc(callId).update({ status: "ACTIVE" }));

  // Bob answers the call
  await assertSucceeds(bobDb.collection("calls").doc(callId).update({ status: "ACTIVE", answeredAt: ts, updatedAt: ts }));

  // Participants can send real-time audio clips; outsiders cannot spoof
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).collection("call_clips").doc("clip_1").set({
      callId,
      senderId: BOB_UID,
      participantUids: participants,
      mimeType: "audio/wav",
      durationMs: 1200,
      label: "Chime",
      audioBase64: "UklGRg==",
      createdAt: ts,
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("call_clips").doc("clip_bad").set({
      callId,
      senderId: "charlie_789",
      participantUids: [ALICE_UID, "charlie_789"],
      mimeType: "audio/wav",
      durationMs: 500,
      label: "Spoof",
      audioBase64: "UklGRg==",
      createdAt: ts,
    })
  );
});

test("Realtime saved contacts enforce strict owner-only privacy", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  // Alice can create, update, read, and delete her own contacts
  const contactRef = aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("u_bob");
  await assertSucceeds(
    contactRef.set({
      userId: ALICE_UID,
      displayName: "Bob",
      phoneNumber: "+1 555 010 2030",
      handle: "@bob",
      accountNumber: "0732884216",
      linkedUid: BOB_UID,
      about: "Hey there! I am using VibeReel",
      isFavorite: false,
      source: "MANUAL",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(contactRef.get());
  await assertSucceeds(contactRef.update({ userId: ALICE_UID, isFavorite: true, updatedAt: ts }));

  // Bob cannot read, modify, spoof, or delete Alice's saved contacts
  const bobViewRef = bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc("u_bob");
  await assertFails(bobViewRef.get());
  await assertFails(bobViewRef.update({ userId: ALICE_UID, isFavorite: false }));
  await assertFails(bobViewRef.delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc("spoof").set({
      userId: BOB_UID,
      displayName: "Spoof",
      createdAt: ts,
    })
  );

  // Alice can delete her own contact
  await assertSucceeds(contactRef.delete());
});

test("User lookup table allows signed-in reads and strictly owner-scoped writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  const aliceHandleRef = aliceDb.collection("user_lookup").doc("h_alice");
  await assertSucceeds(
    aliceHandleRef.set({
      lookupKey: "h_alice",
      kind: "HANDLE",
      ownerUid: ALICE_UID,
      displayName: "Alice",
      handle: "@alice",
      accountNumber: "0700111222",
      verified: true,
      updatedAt: ts,
    })
  );

  // Bob (signed in) can look up Alice
  await assertSucceeds(bobDb.collection("user_lookup").doc("h_alice").get());
  await assertSucceeds(bobDb.collection("user_lookup").get());

  // Unauthenticated users cannot read lookup table
  await assertFails(anonDb.collection("user_lookup").doc("h_alice").get());

  // Bob cannot overwrite, spoof, or delete Alice's lookup entry
  await assertFails(bobDb.collection("user_lookup").doc("h_alice").update({ displayName: "Hijacked", ownerUid: BOB_UID }));
  await assertFails(bobDb.collection("user_lookup").doc("h_alice").delete());
  await assertFails(
    bobDb.collection("user_lookup").doc("h_spoof").set({
      lookupKey: "h_spoof",
      kind: "HANDLE",
      ownerUid: ALICE_UID,
      displayName: "Spoof",
      handle: "@spoof",
      accountNumber: "123456",
      verified: true,
      updatedAt: ts,
    })
  );

  // Alice can update and delete her own lookup entry
  await assertSucceeds(
    aliceHandleRef.update({
      ownerUid: ALICE_UID,
      lookupKey: "h_alice",
      displayName: "Alice Creator",
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceHandleRef.delete());
});

test("Live streams enforce host ownership, bounded viewer updates, and real-time comments/gifts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  const streamRef = aliceDb.collection("live_streams").doc("live_1");
  await assertSucceeds(
    streamRef.set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      hostHandle: "@alice",
      title: "Late night studio session",
      category: "Music",
      status: "LIVE",
      stageVideoUrl: "",
      accentColorHex: "#FF2D55",
      viewerCount: 1,
      likesCount: 0,
      giftsCount: 0,
      isMuted: false,
      isCameraOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unauthenticated cannot read or write live streams
  await assertFails(anonDb.collection("live_streams").doc("live_1").get());

  // Bob can read, increment viewer/likes/gifts within bounds, and comment/send gift
  const bobStreamRef = bobDb.collection("live_streams").doc("live_1");
  await assertSucceeds(bobStreamRef.get());
  await assertSucceeds(bobStreamRef.update({ viewerCount: 2, likesCount: 5, giftsCount: 10, updatedAt: ts }));
  await assertFails(bobStreamRef.update({ status: "ENDED", updatedAt: ts }));
  await assertFails(bobStreamRef.update({ likesCount: 9999, updatedAt: ts }));

  await assertSucceeds(
    bobStreamRef.collection("comments").doc("c_1").set({
      streamId: "live_1",
      senderId: BOB_UID,
      senderName: "Bob",
      senderHandle: "@bob",
      text: "Sent a Rose!",
      kind: "GIFT",
      giftIcon: "🌹",
      giftCoins: 1,
      createdAt: ts,
    })
  );
  await assertFails(
    bobStreamRef.collection("comments").doc("c_spoof").set({
      streamId: "live_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      senderHandle: "@alice",
      text: "Spoof",
      kind: "COMMENT",
      createdAt: ts,
    })
  );

  // Host Alice can end her live stream and moderate comments
  await assertSucceeds(streamRef.collection("comments").doc("c_1").delete());
  await assertSucceeds(streamRef.update({ status: "ENDED", endedAt: ts, updatedAt: ts }));
  await assertFails(bobStreamRef.delete());
  await assertSucceeds(streamRef.delete());
});

test("Stories enforce owner-only edits/deletes while allowing signed-in view tracking and reactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  const storyRef = aliceDb.collection("stories").doc("story_1");
  await assertSucceeds(
    storyRef.set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "@alice",
      mediaType: "TEXT",
      mediaDataBase64: "",
      mediaUrl: "",
      caption: "Hello from the studio!",
      backgroundHex: "#FF2D55",
      backgroundEndHex: "#8B5CF6",
      privacy: "PUBLIC",
      viewerIds: [ALICE_UID],
      reactions: {},
      expiresAtMillis: Date.now() + 86400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(anonDb.collection("stories").doc("story_1").get());

  // Bob can read, mark viewed, and react, but cannot change caption or delete Alice's story
  const bobStoryRef = bobDb.collection("stories").doc("story_1");
  await assertSucceeds(bobStoryRef.get());
  await assertSucceeds(
    bobStoryRef.update({
      viewerIds: [ALICE_UID, BOB_UID],
      reactions: { "🔥": 1 },
      updatedAt: ts,
    })
  );
  await assertFails(bobStoryRef.update({ caption: "Hacked!", updatedAt: ts }));
  await assertFails(bobStoryRef.delete());

  // Owner Alice can delete her own story
  await assertSucceeds(storyRef.delete());
});

test("Gift wallets enforce starter balance, owner spending, and cross-user diamond credits only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  // Cannot mint arbitrary coins on creation
  await assertFails(
    aliceDb.collection("gift_wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      coinBalance: 99999,
      diamondsEarned: 0,
      totalGiftsSent: 0,
      totalGiftsReceived: 0,
      totalCoinsSpent: 0,
      updatedAt: ts,
    })
  );

  // Valid starter wallet creation (200 welcome coins)
  await assertSucceeds(
    aliceDb.collection("gift_wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      coinBalance: 200,
      diamondsEarned: 0,
      totalGiftsSent: 0,
      totalGiftsReceived: 0,
      totalCoinsSpent: 0,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("gift_wallets").doc(BOB_UID).set({
      userId: BOB_UID,
      coinBalance: 200,
      diamondsEarned: 0,
      totalGiftsSent: 0,
      totalGiftsReceived: 0,
      totalCoinsSpent: 0,
      updatedAt: ts,
    })
  );

  await assertFails(anonDb.collection("gift_wallets").doc(ALICE_UID).get());

  // Alice spends 50 coins to gift Bob -> debit Alice, strictly credit Bob's diamonds/received count
  await assertSucceeds(
    aliceDb.collection("gift_wallets").doc(ALICE_UID).update({
      coinBalance: 150,
      totalGiftsSent: 1,
      totalCoinsSpent: 50,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("gift_wallets").doc(BOB_UID).update({
      diamondsEarned: 50,
      totalGiftsReceived: 1,
      updatedAt: ts,
    })
  );

  // Alice CANNOT steal Bob's coins or decrease Bob's diamonds
  await assertFails(
    aliceDb.collection("gift_wallets").doc(BOB_UID).update({
      coinBalance: 0,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("gift_wallets").doc(BOB_UID).update({
      diamondsEarned: 10,
      updatedAt: ts,
    })
  );
});

test("Gift transactions are immutable, validate math, and allow LIVE leaderboard reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = pastDate();

  // Bad totalCoins math rejected
  await assertFails(
    aliceDb.collection("gift_transactions").doc("gtx_bad").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderHandle: "@alice",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      recipientHandle: "@bob",
      participantUids: [ALICE_UID, BOB_UID],
      giftId: "rocket",
      giftName: "Rocket",
      giftEmoji: "🚀",
      giftTier: "PREMIUM",
      accentHex: "#8B5CF6",
      quantity: 5,
      unitCoins: 50,
      totalCoins: 50,
      sourceType: "LIVE",
      sourceId: "live_1",
      note: "Go Bob!",
      createdAt: ts,
    })
  );

  // Valid LIVE gift transaction readable by viewers (for Top Gifters leaderboard)
  await assertSucceeds(
    aliceDb.collection("gift_transactions").doc("gtx_live_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderHandle: "@alice",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      recipientHandle: "@bob",
      participantUids: [ALICE_UID, BOB_UID],
      giftId: "rocket",
      giftName: "Rocket",
      giftEmoji: "🚀",
      giftTier: "PREMIUM",
      accentHex: "#8B5CF6",
      quantity: 2,
      unitCoins: 50,
      totalCoins: 100,
      sourceType: "LIVE",
      sourceId: "live_1",
      note: "Go Bob!",
      createdAt: ts,
    })
  );
  await assertSucceeds(charlieDb.collection("gift_transactions").where("sourceType", "==", "LIVE").get());

  // Valid CHAT gift transaction is private to participants
  await assertSucceeds(
    aliceDb.collection("gift_transactions").doc("gtx_chat_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderHandle: "@alice",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      recipientHandle: "@bob",
      participantUids: [ALICE_UID, BOB_UID],
      giftId: "rose",
      giftName: "Rose",
      giftEmoji: "🌹",
      giftTier: "CLASSIC",
      accentHex: "#FF2D55",
      quantity: 3,
      unitCoins: 1,
      totalCoins: 3,
      sourceType: "CHAT",
      sourceId: "conv_1",
      note: "Thanks!",
      createdAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("gift_transactions").doc("gtx_chat_1").get());
  await assertFails(charlieDb.collection("gift_transactions").doc("gtx_chat_1").get());

  // Immutable: cannot update or delete
  await assertFails(aliceDb.collection("gift_transactions").doc("gtx_chat_1").delete());
  await assertFails(aliceDb.collection("gift_transactions").doc("gtx_chat_1").update({ note: "Edited" }));
});

test("LIVE guests enforce join request/approval workflow, host invites, and no self-approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = pastDate();

  const streamRef = aliceDb.collection("live_streams").doc("live_guests_1");
  await assertSucceeds(
    streamRef.set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      hostHandle: "@alice",
      title: "Multi-guest talk show",
      category: "Chatting",
      status: "LIVE",
      stageVideoUrl: "",
      accentColorHex: "#FF2D55",
      viewerCount: 1,
      likesCount: 0,
      giftsCount: 0,
      isMuted: false,
      isCameraOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot self-approve directly on create
  await assertFails(
    bobDb.collection("live_streams").doc("live_guests_1").collection("guests").doc(BOB_UID).set({
      streamId: "live_guests_1",
      hostUid: ALICE_UID,
      userId: BOB_UID,
      displayName: "Bob",
      handle: "@bob",
      status: "APPROVED",
      role: "GUEST",
      isMuted: false,
      isCameraOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob requests to join
  const bobGuestRef = bobDb.collection("live_streams").doc("live_guests_1").collection("guests").doc(BOB_UID);
  await assertSucceeds(
    bobGuestRef.set({
      streamId: "live_guests_1",
      hostUid: ALICE_UID,
      userId: BOB_UID,
      displayName: "Bob",
      handle: "@bob",
      status: "REQUESTED",
      role: "GUEST",
      isMuted: false,
      isCameraOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot approve his own pending request
  await assertFails(bobGuestRef.update({ status: "APPROVED", updatedAt: ts }));

  // Host Alice approves Bob
  await assertSucceeds(
    streamRef.collection("guests").doc(BOB_UID).update({ status: "APPROVED", updatedAt: ts })
  );

  // Approved guest Bob can mute himself
  await assertSucceeds(bobGuestRef.update({ isMuted: true, updatedAt: ts }));

  // Host Alice invites/adds Charlie directly
  await assertSucceeds(
    streamRef.collection("guests").doc("charlie_789").set({
      streamId: "live_guests_1",
      hostUid: ALICE_UID,
      userId: "charlie_789",
      displayName: "Charlie",
      handle: "@charlie",
      status: "INVITED",
      role: "CO_HOST",
      isMuted: false,
      isCameraOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie accepts the invite
  await assertSucceeds(
    charlieDb.collection("live_streams").doc("live_guests_1").collection("guests").doc("charlie_789")
      .update({ status: "APPROVED", updatedAt: ts })
  );

  // Bob cannot kick Charlie
  await assertFails(
    bobDb.collection("live_streams").doc("live_guests_1").collection("guests").doc("charlie_789")
      .update({ status: "DECLINED", updatedAt: ts })
  );
});

test("LIVE shop items and orders enforce seller listing, atomic stock sales, and participant privacy", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = pastDate();

  const streamRef = aliceDb.collection("live_streams").doc("live_shop_1");
  await assertSucceeds(
    streamRef.set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      hostHandle: "@alice",
      title: "Studio Merch Drop",
      category: "Chatting",
      status: "LIVE",
      stageVideoUrl: "",
      accentColorHex: "#FF2D55",
      viewerCount: 1,
      likesCount: 0,
      giftsCount: 0,
      isMuted: false,
      isCameraOn: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-host Bob cannot list an item on Alice's LIVE
  await assertFails(
    bobDb.collection("live_streams").doc("live_shop_1").collection("shop_items").doc("item_bad").set({
      streamId: "live_shop_1",
      sellerUid: BOB_UID,
      sellerName: "Bob",
      title: "Unauthorized item",
      description: "",
      category: "Tech",
      emoji: "🎧",
      accentHex: "#10B981",
      priceUsd: 25.0,
      stock: 5,
      soldCount: 0,
      isPinned: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Host Alice lists a pinned item
  const itemRef = streamRef.collection("shop_items").doc("item_1");
  await assertSucceeds(
    itemRef.set({
      streamId: "live_shop_1",
      sellerUid: ALICE_UID,
      sellerName: "Alice",
      title: "Neon Studio Hoodie",
      description: "Limited live drop",
      category: "Fashion",
      emoji: "🧥",
      accentHex: "#10B981",
      priceUsd: 45.0,
      stock: 5,
      soldCount: 0,
      isPinned: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Buyer Bob cannot tamper with priceUsd or delete Alice's item
  const bobItemRef = bobDb.collection("live_streams").doc("live_shop_1").collection("shop_items").doc("item_1");
  await assertFails(bobItemRef.update({ priceUsd: 1.0, updatedAt: ts }));
  await assertFails(bobItemRef.delete());

  // Buyer Bob cannot decrement stock without matching soldCount increment
  await assertFails(bobItemRef.update({ stock: 3, soldCount: 0, updatedAt: ts }));

  // Valid purchase update by Bob (buys 2 -> stock 5->3, soldCount 0->2)
  await assertSucceeds(bobItemRef.update({ stock: 3, soldCount: 2, updatedAt: ts }));

  // Bob records immutable order receipt
  await assertSucceeds(
    bobDb.collection("live_streams").doc("live_shop_1").collection("shop_orders").doc("ord_1").set({
      streamId: "live_shop_1",
      itemId: "item_1",
      itemTitle: "Neon Studio Hoodie",
      itemEmoji: "🧥",
      buyerUid: BOB_UID,
      buyerName: "Bob",
      sellerUid: ALICE_UID,
      participantUids: [BOB_UID, ALICE_UID],
      quantity: 2,
      unitPriceUsd: 45.0,
      totalUsd: 90.0,
      status: "PAID",
      createdAt: ts,
    })
  );

  // Seller Alice and Buyer Bob can read order; outsider Charlie cannot
  await assertSucceeds(streamRef.collection("shop_orders").doc("ord_1").get());
  await assertSucceeds(bobDb.collection("live_streams").doc("live_shop_1").collection("shop_orders").doc("ord_1").get());
  await assertFails(charlieDb.collection("live_streams").doc("live_shop_1").collection("shop_orders").doc("ord_1").get());
  await assertFails(bobDb.collection("live_streams").doc("live_shop_1").collection("shop_orders").doc("ord_1").delete());
});

test("VIP UGX account 0732884216 and VIP Founder wallets are visible and writable only to the owner", async () => {
  const ts = pastDate();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const vipPhoneOwnerDb = testEnv.authenticatedContext("vip_phone_uid", {
    phone_number: "+256732884216",
  }).firestore();
  const founderDb = testEnv.authenticatedContext("founder_uid", {
    email: "elijahnabimanya80@gmail.com",
  }).firestore();

  const vipRefAlice = aliceDb.collection("wallet_accounts").doc("elijah_vip_ugx_0732884216");
  const vipRefOwner = vipPhoneOwnerDb.collection("wallet_accounts").doc("elijah_vip_ugx_0732884216");
  const vipRefFounder = founderDb.collection("wallet_accounts").doc("elijah_vip_ugx_0732884216");
  const vipRefBob = bobDb.collection("wallet_accounts").doc("elijah_vip_ugx_0732884216");

  // Regular user cannot create VIP UGX account even with valid initial payload
  await assertFails(
    vipRefAlice.set({
      ownerUid: "ELIJAH_VIP_UGX_0732884216",
      accountNumber: "0732884216",
      name: "Elijah VIP UGX",
      handle: "@vip_ugx",
      tierLabel: "VIP Platinum • UGX",
      currency: "UGX",
      balance: 500000000,
      isTreasury: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Forged balance or wrong currency on create fails even for the verified owner
  await assertFails(
    vipRefOwner.set({
      ownerUid: "ELIJAH_VIP_UGX_0732884216",
      accountNumber: "0732884216",
      name: "Elijah VIP UGX",
      currency: "UGX",
      balance: 999999999,
      isTreasury: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user cannot claim reserved account number 0732884216
  await assertFails(
    bobDb.collection("wallet_accounts").doc(BOB_UID).set(validUserWallet(BOB_UID, "0732884216", "Bob", 0.0))
  );

  // Verified phone owner creates the VIP UGX wallet at exact UGX 500,000,000
  await assertSucceeds(
    vipRefOwner.set({
      ownerUid: "ELIJAH_VIP_UGX_0732884216",
      accountNumber: "0732884216",
      name: "Elijah VIP UGX",
      handle: "@vip_ugx",
      tierLabel: "VIP Platinum • UGX",
      currency: "UGX",
      balance: 500000000,
      isTreasury: false,
      cardFrozen: false,
      virtualCardLast4: "4216",
      monthlySpendLimit: 100000000,
      accentColorHex: "#F59E0B",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create regular user wallets and Founder's VIP Founder wallet
  await assertSucceeds(
    aliceDb.collection("wallet_accounts").doc(ALICE_UID).set(validUserWallet(ALICE_UID, "0712884216", "Alice", 0.0))
  );
  await assertSucceeds(
    founderDb.collection("wallet_accounts").doc("founder_uid").set({
      ...validUserWallet("founder_uid", "0700112233", "Founder", 0.0),
      tierLabel: "VIP Founder",
    })
  );

  // Non-owners cannot get, list unscoped, probe by accountNumber, debit, or credit the VIP UGX account
  await assertFails(vipRefAlice.get());
  await assertFails(vipRefBob.get());
  await assertFails(aliceDb.collection("wallet_accounts").get());
  await assertFails(aliceDb.collection("wallet_accounts").where("accountNumber", "==", "0732884216").get());
  await assertFails(vipRefBob.update({ balance: 499000000, updatedAt: ts }));
  await assertFails(vipRefBob.update({ balance: 500050000, updatedAt: ts }));

  // Non-owners cannot get Founder's VIP Founder wallet doc either
  await assertFails(aliceDb.collection("wallet_accounts").doc("founder_uid").get());

  // Non-owner can still read and list their own wallet
  await assertSucceeds(aliceDb.collection("wallet_accounts").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("wallet_accounts").where("ownerUid", "==", ALICE_UID).get());

  // Verified phone owner (+256732884216) and founder email can read, list, and update the VIP UGX account
  await assertSucceeds(vipRefOwner.get());
  await assertSucceeds(vipPhoneOwnerDb.collection("wallet_accounts").get());
  await assertSucceeds(
    vipRefOwner.update({
      balance: 499050000,
      updatedAt: ts,
    })
  );
  await assertSucceeds(vipRefFounder.get());
  await assertSucceeds(
    vipRefFounder.update({
      balance: 499000000,
      updatedAt: ts,
    })
  );
});

test("Marketplace items and orders enforce seller ownership, atomic stock updates, and strict Pay-First delivery lock", async () => {
  const ts = pastDate();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();

  // Starter Express catalog item can be seeded deterministically
  const expressRef = aliceDb.collection("market_items").doc("mkt_express_galaxy_buds");
  await assertSucceeds(
    expressRef.set({
      sellerUid: "ELIJAH_MARKET_HUB",
      sellerWalletId: "elijah_treasury",
      sellerName: "Elijah Express Mall",
      sellerHandle: "@elijah_mall",
      sellerPhone: "+256700000001",
      title: "Studio Earbuds Pro",
      description: "ANC wireless earbuds",
      category: "Electronics",
      condition: "Brand New",
      location: "Kampala Central",
      priceUgx: 145000,
      originalPriceUgx: 195000,
      deliveryFeeUgx: 8000,
      estimatedDays: "Same-day",
      stock: 10,
      soldCount: 0,
      emoji: "🎧",
      accentHex: "#00F0FF",
      imageBase64: "",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice posts her own Jiji/Jumia listing
  const aliceItemRef = aliceDb.collection("market_items").doc("mkt_alice_camera");
  await assertSucceeds(
    aliceItemRef.set({
      sellerUid: ALICE_UID,
      sellerWalletId: ALICE_UID,
      sellerName: "Alice",
      sellerHandle: "@alice",
      sellerPhone: "+256712000111",
      title: "Mirrorless 4K Camera",
      description: "Clean creator rig with kit lens",
      category: "Electronics",
      condition: "Like New",
      location: "Entebbe",
      priceUgx: 1200000,
      originalPriceUgx: 1400000,
      deliveryFeeUgx: 15000,
      estimatedDays: "1-2 days",
      stock: 3,
      soldCount: 0,
      emoji: "📷",
      accentHex: "#F59E0B",
      imageBase64: "",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unauthenticated reads fail
  await assertFails(anonDb.collection("market_items").get());

  // Bob cannot tamper with Alice's price or delete her listing
  const bobViewItem = bobDb.collection("market_items").doc("mkt_alice_camera");
  await assertFails(bobViewItem.update({ priceUgx: 1000, updatedAt: ts }));
  await assertFails(bobViewItem.delete());

  // Buyer stock decrement requires matching soldCount increment
  await assertFails(bobViewItem.update({ stock: 2, soldCount: 0, status: "ACTIVE", updatedAt: ts }));
  await assertSucceeds(bobViewItem.update({ stock: 2, soldCount: 1, status: "ACTIVE", updatedAt: ts }));

  // Bob cannot place an order already marked PACKED before payment or without address
  await assertFails(
    bobDb.collection("market_orders").doc("mord_bad_1").set({
      itemId: "mkt_alice_camera",
      itemTitle: "Mirrorless 4K Camera",
      sellerUid: ALICE_UID,
      sellerWalletId: ALICE_UID,
      sellerName: "Alice",
      buyerUid: BOB_UID,
      buyerName: "Bob",
      buyerPhone: "+256741902834",
      deliveryAddress: "Plot 12 Kampala Road",
      deliveryNote: "",
      participantUids: [BOB_UID, ALICE_UID],
      quantity: 1,
      unitPriceUgx: 1200000,
      deliveryFeeUgx: 15000,
      totalUgx: 1215000,
      paymentMethod: "MOBILE_MONEY",
      paymentStatus: "AWAITING_PIN",
      deliveryStatus: "PACKED",
      trackingCode: "DLV-9001",
      courierName: "Elijah Express",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Pending Mobile Money order is allowed ONLY with deliveryStatus == AWAITING_PAYMENT
  const pendingOrderRef = bobDb.collection("market_orders").doc("mord_pending_1");
  await assertSucceeds(
    pendingOrderRef.set({
      itemId: "mkt_alice_camera",
      itemTitle: "Mirrorless 4K Camera",
      sellerUid: ALICE_UID,
      sellerWalletId: ALICE_UID,
      sellerName: "Alice",
      buyerUid: BOB_UID,
      buyerName: "Bob",
      buyerPhone: "+256741902834",
      deliveryAddress: "Plot 12 Kampala Road",
      deliveryNote: "Call on arrival",
      participantUids: [BOB_UID, ALICE_UID],
      quantity: 1,
      unitPriceUgx: 1200000,
      deliveryFeeUgx: 15000,
      totalUgx: 1215000,
      paymentMethod: "MOBILE_MONEY",
      paymentStatus: "AWAITING_PIN",
      deliveryStatus: "AWAITING_PAYMENT",
      trackingCode: "DLV-9002",
      courierName: "Elijah Express",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unpaid order CANNOT be dispatched to PACKED or DELIVERED by seller Alice!
  await assertFails(
    aliceDb.collection("market_orders").doc("mord_pending_1").update({
      paymentMethod: "MOBILE_MONEY",
      paymentStatus: "AWAITING_PIN",
      deliveryStatus: "PACKED",
      courierName: "Elijah Express",
      updatedAt: ts,
    })
  );

  // Once buyer settles payment with wallet, paymentStatus flips AWAITING_PIN -> PAID and deliveryStatus -> PAID_CONFIRMED
  await assertSucceeds(
    pendingOrderRef.update({
      paymentMethod: "ELIJAH_WALLET",
      paymentStatus: "PAID",
      deliveryStatus: "PAID_CONFIRMED",
      updatedAt: ts,
    })
  );

  // Now seller Alice CAN advance paid order through PACKED -> IN_TRANSIT -> DELIVERED
  await assertSucceeds(
    aliceDb.collection("market_orders").doc("mord_pending_1").update({
      paymentMethod: "ELIJAH_WALLET",
      paymentStatus: "PAID",
      deliveryStatus: "PACKED",
      courierName: "Elijah Express",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("market_orders").doc("mord_pending_1").update({
      paymentMethod: "ELIJAH_WALLET",
      paymentStatus: "PAID",
      deliveryStatus: "IN_TRANSIT",
      courierName: "Elijah Express",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("market_orders").doc("mord_pending_1").update({
      paymentMethod: "ELIJAH_WALLET",
      paymentStatus: "PAID",
      deliveryStatus: "DELIVERED",
      courierName: "Elijah Express",
      updatedAt: ts,
    })
  );
});

test("Paid Lab Service pass tiers & expiry updates validate owner & schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      handle: "@alice_lab",
      displayName: "Alice Lab",
      followersCount: 0,
      followingCount: 0,
      totalLikesCount: 0,
      labAccessTier: "NONE",
      labAccessExpiresAt: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can activate valid DAY_PASS, MONTHLY_PRO, UNLIMITED Lab passes
  const futureExp = Date.now() + 86400000;
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      labAccessTier: "DAY_PASS",
      labAccessExpiresAt: futureExp,
      updatedAt: ts,
    })
  );

  // Invalid tier names or negative expiration timestamps fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      labAccessTier: "FREE_FOREVER",
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      labAccessExpiresAt: -10,
      updatedAt: ts,
    })
  );

  // Non-owner cannot alter Alice's Lab pass
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      labAccessTier: "UNLIMITED",
      labAccessExpiresAt: 0,
      updatedAt: ts,
    })
  );
});

test("Marketplace R2 product imageUrl allows HTTPS R2 URLs and rejects insecure schemes", async () => {
  const ts = pastDate();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("market_items").doc("mkt_express_iphone_13").set({
      sellerUid: "ELIJAH_MARKET_HUB",
      sellerWalletId: "elijah_treasury",
      sellerName: "Elijah Official Store",
      sellerHandle: "@elijah_mall",
      sellerPhone: "+256700000001",
      title: "Apple iPhone 13 128GB (Factory Unlocked)",
      description: "R2 product image item",
      category: "Phones",
      condition: "Brand New",
      location: "Kampala • Acacia Mall Hub",
      priceUgx: 1850000,
      originalPriceUgx: 2250000,
      deliveryFeeUgx: 0,
      estimatedDays: "Same-day",
      stock: 7,
      soldCount: 0,
      emoji: "📱",
      accentHex: "#00F0FF",
      imageBase64: "",
      imageUrl: "https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com/elijah/IPHONE13.jpg",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("market_items").doc("mkt_bad_url").set({
      sellerUid: ALICE_UID,
      sellerWalletId: ALICE_UID,
      sellerName: "Alice",
      sellerHandle: "@alice",
      sellerPhone: "+256712000111",
      title: "Bad Image Scheme Phone",
      description: "Insecure http url",
      category: "Phones",
      condition: "Brand New",
      location: "Kampala",
      priceUgx: 1500000,
      deliveryFeeUgx: 0,
      stock: 2,
      soldCount: 0,
      imageUrl: "http://insecure.example.com/IPHONE13.jpg",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});



