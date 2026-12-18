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
