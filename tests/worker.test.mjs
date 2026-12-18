import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

function createMemoryKv() {
  const store = new Map();
  return {
    async get(key) {
      return store.has(key) ? store.get(key) : null;
    },
    async put(key, value) {
      store.set(key, String(value));
    },
    async delete(key) {
      store.delete(key);
    }
  };
}

function makeEnv(overrides = {}) {
  return {
    AUTH_JWT_SECRET: "test-cloudflare-jwt-signing-secret-min-32-chars",
    AUTH_KV: createMemoryKv(),
    SMS_WEBHOOK_URL: "https://sms.example.test/send",
    SMS_WEBHOOK_SECRET: "sms-webhook-hmac-secret",
    ALLOWED_ORIGIN: "https://app.elijah.example",
    ...overrides
  };
}

function postJson(url, body, headers = {}) {
  return new Request(url, {
    method: "POST",
    headers: { "Content-Type": "application/json", ...headers },
    body: JSON.stringify(body)
  });
}

test("GET /health reports backend capabilities", async () => {
  const env = makeEnv();
  const res = await worker.fetch(new Request("https://worker.test/health"), env);
  assert.equal(res.status, 200);
  const data = await res.json();
  assert.equal(data.ok, true);
  assert.equal(data.authConfigured, true);
  assert.equal(data.smsConfigured, true);
  assert.equal(data.kvBound, true);
});

test("phone OTP send -> wrong code rejected -> right code verified -> me -> refresh -> logout", async () => {
  const sentSms = [];
  const origFetch = globalThis.fetch;
  globalThis.fetch = async (url, init) => {
    if (String(url) === "https://sms.example.test/send") {
      sentSms.push(JSON.parse(init.body));
      return new Response(JSON.stringify({ ok: true }), { status: 200 });
    }
    throw new Error(`Unexpected fetch: ${url}`);
  };

  try {
    const env = makeEnv();
    const phone = "+256732884216";

    // Send OTP
    const sendRes = await worker.fetch(
      postJson("https://worker.test/api/auth/send-code", { phone, purpose: "LOGIN" }),
      env
    );
    assert.equal(sendRes.status, 200);
    const sendData = await sendRes.json();
    assert.equal(sendData.ok, true);
    assert.ok(sendData.challengeToken);
    assert.equal(sendData.code, undefined, "OTP code must never be returned in API response");
    assert.equal(sentSms.length, 1);
    const realCode = sentSms[0].code;
    assert.match(realCode, /^[0-9]{6}$/);

    // Immediate resend hits 60s cooldown
    const rateRes = await worker.fetch(
      postJson("https://worker.test/api/auth/send-code", { phone }),
      env
    );
    assert.equal(rateRes.status, 429);

    // Wrong OTP is rejected
    const wrongCode = realCode === "000000" ? "111111" : "000000";
    const badRes = await worker.fetch(
      postJson("https://worker.test/api/auth/verify-code", {
        phone,
        code: wrongCode,
        challengeToken: sendData.challengeToken
      }),
      env
    );
    assert.equal(badRes.status, 401);

    // Correct OTP succeeds & issues JWT + refreshToken
    const okRes = await worker.fetch(
      postJson("https://worker.test/api/auth/verify-code", {
        phone,
        code: realCode,
        challengeToken: sendData.challengeToken,
        displayName: "Elijah",
        countryIso: "UG"
      }),
      env
    );
    assert.equal(okRes.status, 200);
    const okData = await okRes.json();
    assert.equal(okData.ok, true);
    assert.equal(okData.user.phone, phone);
    assert.equal(okData.user.phoneVerified, true);
    assert.equal(okData.user.accountNumber, "0732884216");
    assert.ok(okData.token);
    assert.ok(okData.refreshToken);

    // Replaying the same consumed OTP challenge fails
    const replayRes = await worker.fetch(
      postJson("https://worker.test/api/auth/verify-code", {
        phone,
        code: realCode,
        challengeToken: sendData.challengeToken
      }),
      env
    );
    assert.equal(replayRes.status, 401);

    // GET /api/auth/me with Bearer token succeeds
    const meRes = await worker.fetch(
      new Request("https://worker.test/api/auth/me", {
        headers: { Authorization: `Bearer ${okData.token}` }
      }),
      env
    );
    assert.equal(meRes.status, 200);
    const meData = await meRes.json();
    assert.equal(meData.user.uid, okData.user.uid);

    // GET /api/auth/me without token fails
    const unauthRes = await worker.fetch(new Request("https://worker.test/api/auth/me"), env);
    assert.equal(unauthRes.status, 401);

    // Refresh token rotates cleanly
    const refreshRes = await worker.fetch(
      postJson("https://worker.test/api/auth/refresh", { refreshToken: okData.refreshToken }),
      env
    );
    assert.equal(refreshRes.status, 200);
    const refreshData = await refreshRes.json();
    assert.ok(refreshData.token);
    assert.ok(refreshData.refreshToken);

    // Old refresh token is invalidated
    const oldRefreshRes = await worker.fetch(
      postJson("https://worker.test/api/auth/refresh", { refreshToken: okData.refreshToken }),
      env
    );
    assert.equal(oldRefreshRes.status, 401);

    // Logout revokes new refresh token
    const logoutRes = await worker.fetch(
      postJson("https://worker.test/api/auth/logout", { refreshToken: refreshData.refreshToken }),
      env
    );
    assert.equal(logoutRes.status, 200);
    const afterLogoutRes = await worker.fetch(
      postJson("https://worker.test/api/auth/refresh", { refreshToken: refreshData.refreshToken }),
      env
    );
    assert.equal(afterLogoutRes.status, 401);
  } finally {
    globalThis.fetch = origFetch;
  }
});

test("email register and login use salted PBKDF2 hashing and strict CORS", async () => {
  const env = makeEnv();
  const regRes = await worker.fetch(
    postJson(
      "https://worker.test/api/auth/register",
      {
        email: "creator@elijah.app",
        password: "StrongPassword!9",
        displayName: "Elijah Creator"
      },
      { Origin: "https://app.elijah.example" }
    ),
    env
  );
  assert.equal(regRes.status, 201);
  assert.equal(regRes.headers.get("Access-Control-Allow-Origin"), "https://app.elijah.example");
  const regData = await regRes.json();
  assert.equal(regData.user.email, "creator@elijah.app");

  // Disallowed origin does NOT receive Access-Control-Allow-Origin
  const badLogin = await worker.fetch(
    postJson(
      "https://worker.test/api/auth/login",
      { email: "creator@elijah.app", password: "WrongPassword" },
      { Origin: "https://evil.example" }
    ),
    env
  );
  assert.equal(badLogin.status, 401);
  assert.equal(badLogin.headers.get("Access-Control-Allow-Origin"), null);

  // Valid login succeeds
  const goodLogin = await worker.fetch(
    postJson("https://worker.test/api/auth/login", {
      email: "creator@elijah.app",
      password: "StrongPassword!9"
    }),
    env
  );
  assert.equal(goodLogin.status, 200);
  const loginData = await goodLogin.json();
  assert.equal(loginData.user.uid, regData.user.uid);
});

async function createTestServiceAccountJson(projectId = "elijah-test-proj") {
  const pair = await crypto.subtle.generateKey(
    {
      name: "RSASSA-PKCS1-v1_5",
      modulusLength: 2048,
      publicExponent: new Uint8Array([1, 0, 1]),
      hash: "SHA-256"
    },
    true,
    ["sign", "verify"]
  );
  const pkcs8 = await crypto.subtle.exportKey("pkcs8", pair.privateKey);
  const b64 = Buffer.from(pkcs8).toString("base64").match(/.{1,64}/g).join("\n");
  return JSON.stringify({
    project_id: projectId,
    client_email: `firebase-adminsdk@${projectId}.iam.gserviceaccount.com`,
    private_key: `-----BEGIN PRIVATE KEY-----\n${b64}\n-----END PRIVATE KEY-----\n`
  });
}

test("new worker checks Firebase Firestore for phone and saves if missing, else reuses existing account", async () => {
  const sentSms = [];
  const firestoreDocs = new Map();
  const origFetch = globalThis.fetch;

  globalThis.fetch = async (url, init = {}) => {
    const u = String(url);
    if (u === "https://sms.example.test/send") {
      sentSms.push(JSON.parse(init.body));
      return new Response(JSON.stringify({ ok: true }), { status: 200 });
    }
    if (u === "https://oauth2.googleapis.com/token") {
      return new Response(
        JSON.stringify({ access_token: "ya29.test-token", expires_in: 3600 }),
        { status: 200 }
      );
    }
    if (u.startsWith("https://firestore.googleapis.com/v1/projects/elijah-test-proj/databases/ai-studio-android-vibereel-352b9abf-ee0b-4b2c-85fe-93297031a0dd/documents/")) {
      const parsedUrl = new URL(u);
      const docPath = parsedUrl.pathname.split("/documents/")[1];
      const method = (init.method || "GET").toUpperCase();
      assert.equal(init.headers?.Authorization, "Bearer ya29.test-token");
      if (method === "GET") {
        if (!firestoreDocs.has(docPath)) {
          return new Response(JSON.stringify({ error: { status: "NOT_FOUND" } }), { status: 404 });
        }
        return new Response(JSON.stringify({ fields: firestoreDocs.get(docPath) }), { status: 200 });
      }
      if (method === "PATCH") {
        const body = JSON.parse(init.body);
        const mask = parsedUrl.searchParams.getAll("updateMask.fieldPaths");
        const existing = firestoreDocs.get(docPath) || {};
        if (mask.length > 0) {
          const merged = { ...existing };
          for (const field of mask) {
            if (field in body.fields) merged[field] = body.fields[field];
          }
          firestoreDocs.set(docPath, merged);
        } else {
          firestoreDocs.set(docPath, body.fields);
        }
        return new Response(JSON.stringify({ fields: firestoreDocs.get(docPath) }), { status: 200 });
      }
    }
    throw new Error(`Unexpected fetch: ${u}`);
  };

  try {
    const saJson = await createTestServiceAccountJson("elijah-test-proj");
    const env = makeEnv({ FIREBASE_SERVICE_ACCOUNT_JSON: saJson });
    const phone = "+256700112233";

    // /health advertises new auth worker + Firestore enabled
    const healthRes = await worker.fetch(new Request("https://auth.worker.test/health"), env);
    const healthData = await healthRes.json();
    assert.equal(healthData.service, "elijah-auth-worker");
    assert.equal(healthData.firebaseFirestoreEnabled, true);

    // 1. Check before saving -> exists: false
    const chk1 = await worker.fetch(
      postJson("https://auth.worker.test/api/auth/check-phone", { phone }),
      env
    );
    assert.equal(chk1.status, 200);
    const chk1Data = await chk1.json();
    assert.equal(chk1Data.exists, false);
    assert.equal(chk1Data.source, "firebase");

    // 2. Verify new phone -> NEW_SAVED into Firebase Firestore + Custom Token issued
    const send1 = await worker.fetch(
      postJson("https://auth.worker.test/api/auth/send-code", { phone }),
      env
    );
    const send1Data = await send1.json();
    const verify1 = await worker.fetch(
      postJson("https://auth.worker.test/api/auth/verify-code", {
        phone,
        code: sentSms[0].code,
        challengeToken: send1Data.challengeToken,
        displayName: "Grace",
        countryIso: "UG"
      }),
      env
    );
    assert.equal(verify1.status, 200);
    const v1Data = await verify1.json();
    assert.equal(v1Data.accountAction, "NEW_SAVED");
    assert.equal(v1Data.firebaseSynced, true);
    assert.ok(v1Data.firebaseCustomToken);
    assert.ok(firestoreDocs.has("user_lookup/p_700112233"));
    assert.ok(firestoreDocs.has(`users/${v1Data.user.uid}`));

    // 3. Check after saving -> exists: true
    const chk2 = await worker.fetch(
      postJson("https://auth.worker.test/api/auth/check-phone", { phone }),
      env
    );
    const chk2Data = await chk2.json();
    assert.equal(chk2Data.exists, true);
    assert.equal(chk2Data.source, "firebase");

    // 4. Verify an already-saved Firebase number -> EXISTING_FOUND, preserves existing ownerUid & profile
    const preSavedPhone = "+256777998877";
    firestoreDocs.set("user_lookup/p_777998877", {
      lookupKey: { stringValue: "p_777998877" },
      kind: { stringValue: "PHONE" },
      ownerUid: { stringValue: "fb_existing_uid_42" },
      displayName: { stringValue: "Samuel Existing" },
      handle: { stringValue: "@samuel_og" },
      accountNumber: { stringValue: "256777998877" },
      verified: { booleanValue: true }
    });
    firestoreDocs.set("users/fb_existing_uid_42", {
      userId: { stringValue: "fb_existing_uid_42" },
      displayName: { stringValue: "Samuel Existing" },
      handle: { stringValue: "@samuel_og" },
      followersCount: { integerValue: "128" },
      labAccessTier: { stringValue: "MONTHLY_PRO" }
    });

    const send2 = await worker.fetch(
      postJson("https://auth.worker.test/api/auth/send-code", { phone: preSavedPhone }),
      env
    );
    const send2Data = await send2.json();
    const verify2 = await worker.fetch(
      postJson("https://auth.worker.test/api/auth/verify-code", {
        phone: preSavedPhone,
        code: sentSms[1].code,
        challengeToken: send2Data.challengeToken
      }),
      env
    );
    assert.equal(verify2.status, 200);
    const v2Data = await verify2.json();
    assert.equal(v2Data.accountAction, "EXISTING_FOUND");
    assert.equal(v2Data.firebaseSynced, true);
    assert.equal(v2Data.user.uid, "fb_existing_uid_42");
    assert.equal(v2Data.user.displayName, "Samuel Existing");
    assert.equal(v2Data.user.handle, "@samuel_og");
    // Existing profile stats/tier must NOT be overwritten
    assert.equal(
      firestoreDocs.get("users/fb_existing_uid_42").followersCount.integerValue,
      "128"
    );
    assert.equal(
      firestoreDocs.get("users/fb_existing_uid_42").labAccessTier.stringValue,
      "MONTHLY_PRO"
    );
  } finally {
    globalThis.fetch = origFetch;
  }
});

test("no-SMS phone-register rejects existing Firebase number with 409 and registers new number directly", async () => {
  const firestoreDocs = new Map();
  const origFetch = globalThis.fetch;

  globalThis.fetch = async (url, init = {}) => {
    const u = String(url);
    if (u === "https://oauth2.googleapis.com/token") {
      return new Response(
        JSON.stringify({ access_token: "ya29.test-nosms", expires_in: 3600 }),
        { status: 200 }
      );
    }
    if (u.startsWith("https://firestore.googleapis.com/v1/projects/elijah-nosms-proj/databases/ai-studio-android-vibereel-352b9abf-ee0b-4b2c-85fe-93297031a0dd/documents/")) {
      const parsedUrl = new URL(u);
      const docPath = parsedUrl.pathname.split("/documents/")[1];
      const method = (init.method || "GET").toUpperCase();
      if (method === "GET") {
        if (!firestoreDocs.has(docPath)) {
          return new Response(JSON.stringify({ error: { status: "NOT_FOUND" } }), { status: 404 });
        }
        return new Response(JSON.stringify({ fields: firestoreDocs.get(docPath) }), { status: 200 });
      }
      if (method === "PATCH") {
        const body = JSON.parse(init.body);
        firestoreDocs.set(docPath, body.fields);
        return new Response(JSON.stringify({ fields: body.fields }), { status: 200 });
      }
    }
    throw new Error(`Unexpected fetch (SMS must NOT be called): ${u}`);
  };

  try {
    const saJson = await createTestServiceAccountJson("elijah-nosms-proj");
    const env = makeEnv({
      FIREBASE_SERVICE_ACCOUNT_JSON: saJson,
      SMS_WEBHOOK_URL: ""
    });

    // New phone succeeds without SMS, saves to Firestore, and signs in
    const newPhone = "+256701234567";
    const regRes = await worker.fetch(
      postJson("https://model.test/api/auth/phone-register", {
        phone: newPhone,
        displayName: "Amina",
        countryIso: "UG"
      }),
      env
    );
    assert.equal(regRes.status, 201);
    const regData = await regRes.json();
    assert.equal(regData.ok, true);
    assert.equal(regData.accountAction, "NEW_SAVED");
    assert.equal(regData.firebaseSynced, true);
    assert.ok(regData.token);
    assert.ok(regData.firebaseCustomToken);
    assert.ok(firestoreDocs.has("user_lookup/p_701234567"));
    assert.ok(firestoreDocs.has(`users/${regData.user.uid}`));

    // Trying the same number again returns 409 asking for another number (no session issued)
    const dupRes = await worker.fetch(
      postJson("https://model.test/api/auth/phone-register", { phone: newPhone }),
      env
    );
    assert.equal(dupRes.status, 409);
    const dupData = await dupRes.json();
    assert.equal(dupData.ok, false);
    assert.equal(dupData.code, "PHONE_ALREADY_EXISTS");
    assert.equal(dupData.token, undefined);
    assert.match(dupData.error, /another phone number/i);
  } finally {
    globalThis.fetch = origFetch;
  }
});

test("POST /api/auth/delete-account deletes user profile, owned lookup docs, and KV records", async () => {
  const firestoreDocs = new Map();
  const origFetch = globalThis.fetch;

  globalThis.fetch = async (url, init = {}) => {
    const u = String(url);
    if (u === "https://oauth2.googleapis.com/token") {
      return new Response(
        JSON.stringify({ access_token: "ya29.test-delete", expires_in: 3600 }),
        { status: 200 }
      );
    }
    if (u.startsWith("https://firestore.googleapis.com/v1/projects/elijah-del-proj/databases/ai-studio-android-vibereel-352b9abf-ee0b-4b2c-85fe-93297031a0dd/documents/")) {
      const parsedUrl = new URL(u);
      const docPath = parsedUrl.pathname.split("/documents/")[1];
      const method = (init.method || "GET").toUpperCase();
      if (method === "GET") {
        if (!firestoreDocs.has(docPath)) {
          return new Response(JSON.stringify({ error: { status: "NOT_FOUND" } }), { status: 404 });
        }
        return new Response(JSON.stringify({ fields: firestoreDocs.get(docPath) }), { status: 200 });
      }
      if (method === "PATCH") {
        const body = JSON.parse(init.body);
        firestoreDocs.set(docPath, body.fields);
        return new Response(JSON.stringify({ fields: body.fields }), { status: 200 });
      }
      if (method === "DELETE") {
        firestoreDocs.delete(docPath);
        return new Response(JSON.stringify({}), { status: 200 });
      }
    }
    throw new Error(`Unexpected fetch: ${u}`);
  };

  try {
    const saJson = await createTestServiceAccountJson("elijah-del-proj");
    const env = makeEnv({
      FIREBASE_SERVICE_ACCOUNT_JSON: saJson,
      SMS_WEBHOOK_URL: ""
    });

    // Unauthenticated request rejected with 401
    const unauth = await worker.fetch(
      postJson("https://model.test/api/auth/delete-account", {}),
      env
    );
    assert.equal(unauth.status, 401);

    // Register a new phone user
    const phone = "+256705551234";
    const regRes = await worker.fetch(
      postJson("https://model.test/api/auth/phone-register", {
        phone,
        displayName: "Delete Me",
        countryIso: "UG"
      }),
      env
    );
    assert.equal(regRes.status, 201);
    const regData = await regRes.json();
    const uid = regData.user.uid;
    assert.ok(firestoreDocs.has(`users/${uid}`));
    assert.ok(firestoreDocs.has("user_lookup/p_705551234"));

    // Plant an unrelated lookup entry owned by someone else
    firestoreDocs.set("user_lookup/p_709999999", {
      ownerUid: { stringValue: "other_user_uid" }
    });

    // Delete account
    const delRes = await worker.fetch(
      postJson(
        "https://model.test/api/auth/delete-account",
        { refreshToken: regData.refreshToken },
        { Authorization: `Bearer ${regData.token}` }
      ),
      env
    );
    assert.equal(delRes.status, 200);
    const delData = await delRes.json();
    assert.equal(delData.ok, true);
    assert.equal(delData.deletedUid, uid);
    assert.equal(delData.firebaseDeleted, true);

    assert.equal(firestoreDocs.has(`users/${uid}`), false);
    assert.equal(firestoreDocs.has("user_lookup/p_705551234"), false);
    assert.equal(firestoreDocs.has("user_lookup/p_709999999"), true);

    // Refresh token and user lookup in KV are gone
    assert.equal(await env.AUTH_KV.get(`user:uid:${uid}`), null);
    assert.equal(await env.AUTH_KV.get(`user:phone:${phone}`), null);
    const refreshAfter = await worker.fetch(
      postJson("https://model.test/api/auth/refresh", { refreshToken: regData.refreshToken }),
      env
    );
    assert.equal(refreshAfter.status, 401);
  } finally {
    globalThis.fetch = origFetch;
  }
});



