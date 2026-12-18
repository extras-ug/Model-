/**
 * Elijah Cloudflare Worker Backend
 * Handles:
 *  - GET  /health               Health check & capability summary
 *  - POST /api/auth/send-code   Server-side phone OTP generation & SMS dispatch
 *  - POST /api/auth/verify-code Server-side OTP verification + signed JWT (+ optional Firebase custom token)
 *  - POST /api/auth/register    Account registration (requires AUTH_KV, PBKDF2-SHA256 password hashing)
 *  - POST /api/auth/login       Password login (requires AUTH_KV, constant-time PBKDF2 check)
 *  - POST /api/auth/refresh     Refresh token exchange & rotation
 *  - GET  /api/auth/me          Verify Bearer JWT and return current user profile
 *  - POST /api/auth/logout      Revoke refresh token / session
 *  - POST /api/collect          OBPay Mobile Money collection proxy
 *  - POST /webhook              OBPay callback relay to GitHub repository_dispatch
 */

const JSON_HEADERS = {
  "Content-Type": "application/json; charset=utf-8",
  "X-Content-Type-Options": "nosniff",
  "Cache-Control": "no-store",
  "Pragma": "no-cache"
};

const MAX_AUTH_BODY_BYTES = 16 * 1024;
const OTP_TTL_SECONDS = 5 * 60;
const OTP_COOLDOWN_SECONDS = 60;
const OTP_MAX_PER_HOUR = 5;
const OTP_MAX_ATTEMPTS = 5;
const ACCESS_TOKEN_TTL_SECONDS = 24 * 60 * 60;
const REFRESH_TOKEN_TTL_SECONDS = 30 * 24 * 60 * 60;
const PBKDF2_ITERATIONS = 100_000;
const FIREBASE_CUSTOM_TOKEN_AUD =
  "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit";

const E164_REGEX = /^\+[1-9][0-9]{6,14}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const OTP_REGEX = /^[0-9]{6}$/;

const textEncoder = new TextEncoder();
const textDecoder = new TextDecoder();

// Best-effort in-isolate memory fallback when AUTH_KV is not yet bound
const memoryConsumedChallenges = new Map();
const memoryChallengeAttempts = new Map();
const memorySendHistory = new Map();
const memoryRevokedTokens = new Map();

function pruneMemoryMaps(nowMs) {
  for (const [k, exp] of memoryConsumedChallenges) {
    if (exp <= nowMs) memoryConsumedChallenges.delete(k);
  }
  for (const [k, entry] of memoryChallengeAttempts) {
    if (entry.exp <= nowMs) memoryChallengeAttempts.delete(k);
  }
  for (const [k, exp] of memoryRevokedTokens) {
    if (exp <= nowMs) memoryRevokedTokens.delete(k);
  }
  for (const [k, list] of memorySendHistory) {
    const filtered = list.filter((ts) => nowMs - ts < 3600_000);
    if (filtered.length === 0) memorySendHistory.delete(k);
    else memorySendHistory.set(k, filtered);
  }
}

function parseAllowedOrigins(env) {
  const raw = String(env.ALLOWED_ORIGIN || "").trim();
  if (!raw) return [];
  return raw
    .split(",")
    .map((o) => o.trim())
    .filter((o) => o.length > 0 && o !== "*");
}

function buildCorsHeaders(request, env, isAuthRoute) {
  const headers = { ...JSON_HEADERS, Vary: "Origin" };
  const origin = request.headers.get("Origin");
  if (!origin) return headers;

  const allowed = parseAllowedOrigins(env);
  if (allowed.includes(origin)) {
    headers["Access-Control-Allow-Origin"] = origin;
    headers["Access-Control-Allow-Methods"] = "GET, POST, OPTIONS";
    headers["Access-Control-Allow-Headers"] = "Content-Type, Authorization, X-Requested-With";
    headers["Access-Control-Max-Age"] = "600";
  } else if (!isAuthRoute && String(env.ALLOWED_ORIGIN || "").trim() === "*") {
    headers["Access-Control-Allow-Origin"] = "*";
    headers["Access-Control-Allow-Methods"] = "GET, POST, OPTIONS";
    headers["Access-Control-Allow-Headers"] = "Content-Type, Authorization";
  }
  return headers;
}

function jsonResponse(payload, status, request, env, isAuthRoute = false) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: buildCorsHeaders(request, env, isAuthRoute)
  });
}

function bytesToBase64Url(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlToBytes(b64u) {
  const padded = b64u.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(b64u.length / 4) * 4, "=");
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function stringToBase64Url(str) {
  return bytesToBase64Url(textEncoder.encode(str));
}

function base64UrlToString(b64u) {
  return textDecoder.decode(base64UrlToBytes(b64u));
}

function bytesToHex(bytes) {
  return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqualBytes(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a[i] ^ b[i];
  }
  return diff === 0;
}

function timingSafeEqualString(a, b) {
  const ab = textEncoder.encode(String(a || ""));
  const bb = textEncoder.encode(String(b || ""));
  return timingSafeEqualBytes(ab, bb);
}

async function importHmacKey(secret) {
  return crypto.subtle.importKey(
    "raw",
    textEncoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign", "verify"]
  );
}

async function hmacSha256Bytes(secret, message) {
  const key = await importHmacKey(secret);
  const sig = await crypto.subtle.sign("HMAC", key, textEncoder.encode(message));
  return new Uint8Array(sig);
}

async function sha256Hex(input) {
  const digest = await crypto.subtle.digest("SHA-256", textEncoder.encode(String(input)));
  return bytesToHex(new Uint8Array(digest));
}

async function hashPassword(password, saltBytes = null) {
  const salt = saltBytes || crypto.getRandomValues(new Uint8Array(16));
  const keyMaterial = await crypto.subtle.importKey(
    "raw",
    textEncoder.encode(password),
    "PBKDF2",
    false,
    ["deriveBits"]
  );
  const derived = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations: PBKDF2_ITERATIONS, hash: "SHA-256" },
    keyMaterial,
    256
  );
  return `pbkdf2$${PBKDF2_ITERATIONS}$${bytesToBase64Url(salt)}$${bytesToBase64Url(new Uint8Array(derived))}`;
}

async function verifyPassword(password, storedHash) {
  const parts = String(storedHash || "").split("$");
  if (parts.length !== 4 || parts[0] !== "pbkdf2") return false;
  const iterations = Number(parts[1]);
  if (!Number.isInteger(iterations) || iterations < 10_000 || iterations > 500_000) return false;
  const salt = base64UrlToBytes(parts[2]);
  const expected = base64UrlToBytes(parts[3]);
  const keyMaterial = await crypto.subtle.importKey(
    "raw",
    textEncoder.encode(password),
    "PBKDF2",
    false,
    ["deriveBits"]
  );
  const derived = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations, hash: "SHA-256" },
    keyMaterial,
    expected.length * 8
  );
  return timingSafeEqualBytes(new Uint8Array(derived), expected);
}

async function signJwtHs256(payload, secret) {
  const headerB64 = stringToBase64Url(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payloadB64 = stringToBase64Url(JSON.stringify(payload));
  const signingInput = `${headerB64}.${payloadB64}`;
  const sig = await hmacSha256Bytes(secret, signingInput);
  return `${signingInput}.${bytesToBase64Url(sig)}`;
}

async function verifyJwtHs256(token, secret) {
  if (typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [headerB64, payloadB64, sigB64] = parts;
  let header;
  try {
    header = JSON.parse(base64UrlToString(headerB64));
  } catch {
    return null;
  }
  if (!header || header.alg !== "HS256") return null;

  const signingInput = `${headerB64}.${payloadB64}`;
  const expectedSig = await hmacSha256Bytes(secret, signingInput);
  let providedSig;
  try {
    providedSig = base64UrlToBytes(sigB64);
  } catch {
    return null;
  }
  if (!timingSafeEqualBytes(expectedSig, providedSig)) return null;

  let payload;
  try {
    payload = JSON.parse(base64UrlToString(payloadB64));
  } catch {
    return null;
  }
  const nowSec = Math.floor(Date.now() / 1000);
  if (!payload || typeof payload.exp !== "number" || payload.exp <= nowSec) {
    return null;
  }
  return payload;
}

function generateSecureOtp() {
  const buf = new Uint32Array(1);
  // Rejection sampling avoids modulo bias across 1,000,000 6-digit codes
  while (true) {
    crypto.getRandomValues(buf);
    if (buf[0] < 4_294_000_000) {
      return String(buf[0] % 1_000_000).padStart(6, "0");
    }
  }
}

function randomId(prefix, byteLen = 12) {
  const bytes = crypto.getRandomValues(new Uint8Array(byteLen));
  return `${prefix}${bytesToHex(bytes)}`;
}

function maskPhone(e164) {
  const clean = String(e164 || "").trim();
  if (clean.length <= 6) return clean;
  return `${clean.slice(0, 6)}••••${clean.slice(-3)}`;
}

function normalizeAccountNumberFromPhone(e164) {
  const digits = String(e164 || "").replace(/\D/g, "");
  if (digits.endsWith("732884216")) return "0732884216";
  return digits.slice(0, 15);
}

function inferCountryFromPhone(e164, fallbackIso = "UG") {
  const clean = String(e164 || "").trim();
  if (clean.startsWith("+256")) return { iso: "UG", currency: "UGX" };
  if (clean.startsWith("+254")) return { iso: "KE", currency: "KES" };
  if (clean.startsWith("+255")) return { iso: "TZ", currency: "TZS" };
  if (clean.startsWith("+250")) return { iso: "RW", currency: "RWF" };
  if (clean.startsWith("+257")) return { iso: "BI", currency: "BIF" };
  if (clean.startsWith("+211")) return { iso: "SS", currency: "SSP" };
  if (clean.startsWith("+234")) return { iso: "NG", currency: "NGN" };
  if (clean.startsWith("+233")) return { iso: "GH", currency: "GHS" };
  if (clean.startsWith("+27")) return { iso: "ZA", currency: "ZAR" };
  if (clean.startsWith("+44")) return { iso: "GB", currency: "GBP" };
  if (clean.startsWith("+1")) return { iso: "US", currency: "USD" };
  if (clean.startsWith("+91")) return { iso: "IN", currency: "INR" };
  return { iso: String(fallbackIso || "UG").toUpperCase().slice(0, 2), currency: "UGX" };
}

function hasJwtSecret(env) {
  const s = String(env.AUTH_JWT_SECRET || "").trim();
  return s.length >= 24 && !s.startsWith("replace_with");
}

function hasSmsProvider(env) {
  const hasTwilio =
    Boolean(env.TWILIO_ACCOUNT_SID) &&
    Boolean(env.TWILIO_AUTH_TOKEN) &&
    Boolean(env.TWILIO_FROM_NUMBER);
  const hasAt =
    Boolean(env.AFRICASTALKING_API_KEY) &&
    Boolean(env.AFRICASTALKING_USERNAME);
  const hasWebhook = Boolean(env.SMS_WEBHOOK_URL);
  return hasTwilio || hasAt || hasWebhook;
}

function isSafeHttpsUrl(rawUrl) {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== "https:") return false;
    const host = parsed.hostname.toLowerCase();
    if (
      host === "localhost" ||
      host === "127.0.0.1" ||
      host === "::1" ||
      host === "169.254.169.254" ||
      host.startsWith("10.") ||
      host.startsWith("192.168.") ||
      /^172\.(1[6-9]|2\d|3[01])\./.test(host)
    ) {
      return false;
    }
    return true;
  } catch {
    return false;
  }
}

async function readJsonBody(request, maxBytes = MAX_AUTH_BODY_BYTES) {
  const lenHeader = Number(request.headers.get("Content-Length") || "0");
  if (lenHeader > maxBytes) {
    return { error: "Request body is too large.", status: 413 };
  }
  const rawText = await request.text();
  if (rawText.length > maxBytes) {
    return { error: "Request body is too large.", status: 413 };
  }
  if (!rawText.trim()) return { data: {} };
  try {
    const data = JSON.parse(rawText);
    if (!data || typeof data !== "object" || Array.isArray(data)) {
      return { error: "Invalid JSON payload.", status: 400 };
    }
    return { data };
  } catch {
    return { error: "Invalid JSON payload.", status: 400 };
  }
}

async function checkAndRecordOtpRateLimit(env, phone, nowMs) {
  const key = `rl:otp:${await sha256Hex(phone)}`;
  let timestamps = [];
  if (env.AUTH_KV) {
    const raw = await env.AUTH_KV.get(key);
    if (raw) {
      try {
        timestamps = JSON.parse(raw);
      } catch {
        timestamps = [];
      }
    }
  } else {
    pruneMemoryMaps(nowMs);
    timestamps = memorySendHistory.get(key) || [];
  }

  const recent = timestamps.filter((ts) => nowMs - ts < 3600_000);
  const last = recent.length > 0 ? recent[recent.length - 1] : 0;
  if (last > 0 && nowMs - last < OTP_COOLDOWN_SECONDS * 1000) {
    const waitSec = Math.ceil((OTP_COOLDOWN_SECONDS * 1000 - (nowMs - last)) / 1000);
    return { allowed: false, retryAfterSeconds: waitSec, message: `Please wait ${waitSec}s before requesting another code.` };
  }
  if (recent.length >= OTP_MAX_PER_HOUR) {
    return { allowed: false, retryAfterSeconds: 900, message: "Too many verification codes sent to this number. Try again later." };
  }

  recent.push(nowMs);
  if (env.AUTH_KV) {
    await env.AUTH_KV.put(key, JSON.stringify(recent), { expirationTtl: 3600 });
  } else {
    memorySendHistory.set(key, recent);
  }
  return { allowed: true };
}

async function dispatchSmsCode(env, e164Phone, code, purpose) {
  const message =
    purpose === "LINK_PHONE"
      ? `Your Elijah verification code is ${code}. It expires in 5 minutes. Do not share this code.`
      : `Your Elijah sign-in code is ${code}. It expires in 5 minutes. Do not share this code.`;

  // Provider 1: Custom HTTPS SMS Webhook (e.g. Termii, Hubtel, Infobip, your gateway)
  if (env.SMS_WEBHOOK_URL) {
    if (!isSafeHttpsUrl(env.SMS_WEBHOOK_URL)) {
      throw new Error("SMS gateway URL must be a valid public HTTPS endpoint.");
    }
    const payload = JSON.stringify({
      phone: e164Phone,
      code,
      message,
      purpose,
      sender: env.SMS_SENDER_ID || "Elijah"
    });
    const headers = { "Content-Type": "application/json" };
    if (env.SMS_WEBHOOK_SECRET) {
      const sig = await hmacSha256Bytes(env.SMS_WEBHOOK_SECRET, payload);
      headers["X-Elijah-Signature"] = bytesToHex(sig);
    }
    const resp = await fetch(env.SMS_WEBHOOK_URL, { method: "POST", headers, body: payload });
    if (!resp.ok) {
      throw new Error("SMS gateway failed to deliver the verification code.");
    }
    return "sms_webhook";
  }

  // Provider 2: Twilio Programmable Messaging
  if (env.TWILIO_ACCOUNT_SID && env.TWILIO_AUTH_TOKEN && env.TWILIO_FROM_NUMBER) {
    const authB64 = btoa(`${env.TWILIO_ACCOUNT_SID}:${env.TWILIO_AUTH_TOKEN}`);
    const form = new URLSearchParams({
      To: e164Phone,
      From: env.TWILIO_FROM_NUMBER,
      Body: message
    });
    const resp = await fetch(
      `https://api.twilio.com/2010-04-01/Accounts/${encodeURIComponent(env.TWILIO_ACCOUNT_SID)}/Messages.json`,
      {
        method: "POST",
        headers: {
          Authorization: `Basic ${authB64}`,
          "Content-Type": "application/x-www-form-urlencoded"
        },
        body: form.toString()
      }
    );
    if (!resp.ok) {
      throw new Error("Twilio could not send the SMS code right now.");
    }
    return "twilio";
  }

  // Provider 3: Africa's Talking (popular in Uganda/Kenya/East Africa)
  if (env.AFRICASTALKING_API_KEY && env.AFRICASTALKING_USERNAME) {
    const endpoint =
      env.AFRICASTALKING_USERNAME === "sandbox"
        ? "https://api.sandbox.africastalking.com/version1/messaging"
        : "https://api.africastalking.com/version1/messaging";
    const form = new URLSearchParams({
      username: env.AFRICASTALKING_USERNAME,
      to: e164Phone,
      message
    });
    if (env.AFRICASTALKING_SENDER_ID) {
      form.set("from", env.AFRICASTALKING_SENDER_ID);
    }
    const resp = await fetch(endpoint, {
      method: "POST",
      headers: {
        apiKey: env.AFRICASTALKING_API_KEY,
        Accept: "application/json",
        "Content-Type": "application/x-www-form-urlencoded"
      },
      body: form.toString()
    });
    if (!resp.ok) {
      throw new Error("Africa's Talking could not send the SMS code right now.");
    }
    return "africastalking";
  }

  const err = new Error("SMS delivery is not configured on the Cloudflare backend yet.");
  err.statusCode = 503;
  throw err;
}

async function computeOtpHash(secret, jti, phone, code) {
  const bytes = await hmacSha256Bytes(secret, `otp:${jti}:${phone}:${code}`);
  return bytesToBase64Url(bytes);
}

async function buildFirebaseCustomTokenIfConfigured(env, user) {
  const rawJson = String(env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim();
  if (!rawJson) return null;
  try {
    const sa = JSON.parse(rawJson);
    if (!sa.client_email || !sa.private_key) return null;
    const pemBody = sa.private_key
      .replace(/-----BEGIN PRIVATE KEY-----/g, "")
      .replace(/-----END PRIVATE KEY-----/g, "")
      .replace(/\s+/g, "");
    const keyDer = Uint8Array.from(atob(pemBody), (c) => c.charCodeAt(0));
    const privateKey = await crypto.subtle.importKey(
      "pkcs8",
      keyDer.buffer,
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["sign"]
    );
    const nowSec = Math.floor(Date.now() / 1000);
    const header = stringToBase64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
    const payload = stringToBase64Url(
      JSON.stringify({
        iss: sa.client_email,
        sub: sa.client_email,
        aud: FIREBASE_CUSTOM_TOKEN_AUD,
        iat: nowSec,
        exp: nowSec + 3600,
        uid: user.uid,
        claims: {
          phone_number: user.phone || undefined,
          phone_verified: Boolean(user.phoneVerified),
          auth_provider: "cloudflare"
        }
      })
    );
    const signingInput = `${header}.${payload}`;
    const sigBuf = await crypto.subtle.sign(
      "RSASSA-PKCS1-v1_5",
      privateKey,
      textEncoder.encode(signingInput)
    );
    return `${signingInput}.${bytesToBase64Url(new Uint8Array(sigBuf))}`;
  } catch {
    return null;
  }
}

async function issueAuthSession(env, user) {
  const nowSec = Math.floor(Date.now() / 1000);
  const accessJti = randomId("at_");
  const refreshJti = randomId("rt_");
  const accessExpiresAt = nowSec + ACCESS_TOKEN_TTL_SECONDS;
  const refreshExpiresAt = nowSec + REFRESH_TOKEN_TTL_SECONDS;

  const accessToken = await signJwtHs256(
    {
      typ: "access",
      jti: accessJti,
      sub: user.uid,
      phone: user.phone || "",
      email: user.email || "",
      phoneVerified: Boolean(user.phoneVerified),
      displayName: user.displayName || "",
      handle: user.handle || "",
      accountNumber: user.accountNumber || "",
      countryIso: user.countryIso || "UG",
      currencyCode: user.currencyCode || "UGX",
      iat: nowSec,
      exp: accessExpiresAt
    },
    env.AUTH_JWT_SECRET
  );

  const refreshToken = await signJwtHs256(
    {
      typ: "refresh",
      jti: refreshJti,
      sub: user.uid,
      iat: nowSec,
      exp: refreshExpiresAt
    },
    env.AUTH_JWT_SECRET
  );

  if (env.AUTH_KV) {
    const rtHash = await sha256Hex(refreshToken);
    await env.AUTH_KV.put(
      `rt:${rtHash}`,
      JSON.stringify({ uid: user.uid, jti: refreshJti, exp: refreshExpiresAt }),
      { expirationTtl: REFRESH_TOKEN_TTL_SECONDS }
    );
  }

  const firebaseCustomToken = await buildFirebaseCustomTokenIfConfigured(env, user);

  return {
    token: accessToken,
    refreshToken,
    expiresAt: accessExpiresAt * 1000,
    ...(firebaseCustomToken ? { firebaseCustomToken } : {})
  };
}

async function getOrCreateUserForPhone(env, e164Phone, { displayName = "", countryIso = "" } = {}) {
  const acctNum = normalizeAccountNumberFromPhone(e164Phone);
  const inferred = inferCountryFromPhone(e164Phone, countryIso || "UG");
  const cleanName = String(displayName || "").trim().slice(0, 60);
  const deterministicUid = `cf_${(await sha256Hex(`phone:${e164Phone}`)).slice(0, 24)}`;

  if (env.AUTH_KV) {
    const phoneKey = `user:phone:${e164Phone}`;
    const existingUid = await env.AUTH_KV.get(phoneKey);
    if (existingUid) {
      const existingRaw = await env.AUTH_KV.get(`user:uid:${existingUid}`);
      if (existingRaw) {
        const existing = JSON.parse(existingRaw);
        const updated = {
          ...existing,
          phoneVerified: true,
          displayName: cleanName || existing.displayName,
          countryIso: countryIso ? countryIso.toUpperCase().slice(0, 2) : existing.countryIso,
          updatedAt: Date.now()
        };
        await env.AUTH_KV.put(`user:uid:${existing.uid}`, JSON.stringify(updated));
        return sanitizePublicUser(updated);
      }
    }

    const user = {
      uid: deterministicUid,
      phone: e164Phone,
      email: "",
      phoneVerified: true,
      displayName: cleanName || (acctNum === "0732884216" ? "Elijah" : `User ${acctNum.slice(-4)}`),
      handle: `@elijah_${acctNum.slice(-6)}`,
      accountNumber: acctNum,
      countryIso: inferred.iso,
      currencyCode: inferred.currency,
      createdAt: Date.now(),
      updatedAt: Date.now()
    };
    await env.AUTH_KV.put(`user:uid:${user.uid}`, JSON.stringify(user));
    await env.AUTH_KV.put(phoneKey, user.uid);
    return sanitizePublicUser(user);
  }

  return sanitizePublicUser({
    uid: deterministicUid,
    phone: e164Phone,
    email: "",
    phoneVerified: true,
    displayName: cleanName || (acctNum === "0732884216" ? "Elijah" : `User ${acctNum.slice(-4)}`),
    handle: `@elijah_${acctNum.slice(-6)}`,
    accountNumber: acctNum,
    countryIso: inferred.iso,
    currencyCode: inferred.currency
  });
}

function sanitizePublicUser(user) {
  return {
    uid: user.uid,
    phone: user.phone || "",
    email: user.email || "",
    phoneVerified: Boolean(user.phoneVerified),
    displayName: user.displayName || "",
    handle: user.handle || "",
    accountNumber: user.accountNumber || "",
    countryIso: user.countryIso || "UG",
    currencyCode: user.currencyCode || "UGX"
  };
}

async function authenticateBearer(request, env) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7).trim();
  if (!token) return null;
  const payload = await verifyJwtHs256(token, env.AUTH_JWT_SECRET);
  if (!payload || payload.typ !== "access") return null;

  if (env.AUTH_KV) {
    const raw = await env.AUTH_KV.get(`user:uid:${payload.sub}`);
    if (raw) {
      return { payload, user: sanitizePublicUser(JSON.parse(raw)) };
    }
  }
  return {
    payload,
    user: sanitizePublicUser({
      uid: payload.sub,
      phone: payload.phone,
      email: payload.email,
      phoneVerified: payload.phoneVerified,
      displayName: payload.displayName,
      handle: payload.handle,
      accountNumber: payload.accountNumber,
      countryIso: payload.countryIso,
      currencyCode: payload.currencyCode
    })
  };
}

async function handleSendCode(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse(
      { ok: false, error: "Cloudflare auth secret (AUTH_JWT_SECRET) is not configured yet." },
      503,
      request,
      env,
      true
    );
  }
  const parsed = await readJsonBody(request);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, true);
  }
  const e164Phone = String(parsed.data.phone || "").trim();
  const purpose = parsed.data.purpose === "LINK_PHONE" ? "LINK_PHONE" : "LOGIN";
  if (!E164_REGEX.test(e164Phone)) {
    return jsonResponse(
      { ok: false, error: "Enter a valid phone number in international format (e.g. +256732884216)." },
      400,
      request,
      env,
      true
    );
  }

  const nowMs = Date.now();
  const rate = await checkAndRecordOtpRateLimit(env, e164Phone, nowMs);
  if (!rate.allowed) {
    return jsonResponse(
      { ok: false, error: rate.message, retryAfterSeconds: rate.retryAfterSeconds },
      429,
      request,
      env,
      true
    );
  }

  if (!hasSmsProvider(env)) {
    return jsonResponse(
      {
        ok: false,
        error: "SMS verification is not configured on the Cloudflare backend yet. Add an SMS provider secret (Twilio, Africa's Talking, or SMS_WEBHOOK_URL)."
      },
      503,
      request,
      env,
      true
    );
  }

  const code = generateSecureOtp();
  const jti = randomId("otp_");
  const nowSec = Math.floor(nowMs / 1000);
  const expSec = nowSec + OTP_TTL_SECONDS;
  const otpHash = await computeOtpHash(env.AUTH_JWT_SECRET, jti, e164Phone, code);

  let deliveryChannel;
  try {
    deliveryChannel = await dispatchSmsCode(env, e164Phone, code, purpose);
  } catch (err) {
    return jsonResponse(
      { ok: false, error: err.message || "Could not send verification SMS right now." },
      err.statusCode || 502,
      request,
      env,
      true
    );
  }

  if (env.AUTH_KV) {
    await env.AUTH_KV.put(
      `otp:${jti}`,
      JSON.stringify({ phone: e164Phone, otpHash, purpose, attempts: 0, exp: expSec }),
      { expirationTtl: OTP_TTL_SECONDS }
    );
  }

  const challengeToken = await signJwtHs256(
    {
      typ: "otp_challenge",
      jti,
      phone: e164Phone,
      purpose,
      otpHash,
      iat: nowSec,
      exp: expSec
    },
    env.AUTH_JWT_SECRET
  );

  return jsonResponse(
    {
      ok: true,
      maskedPhone: maskPhone(e164Phone),
      expiresInSeconds: OTP_TTL_SECONDS,
      challengeToken,
      deliveryChannel
    },
    200,
    request,
    env,
    true
  );
}

async function handleVerifyCode(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse(
      { ok: false, error: "Cloudflare auth secret (AUTH_JWT_SECRET) is not configured yet." },
      503,
      request,
      env,
      true
    );
  }
  const parsed = await readJsonBody(request);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, true);
  }

  const e164Phone = String(parsed.data.phone || "").trim();
  const code = String(parsed.data.code || "").replace(/\D/g, "");
  const challengeToken = String(parsed.data.challengeToken || "").trim();
  const displayName = String(parsed.data.displayName || "").trim().slice(0, 60);
  const countryIso = String(parsed.data.countryIso || "").trim().toUpperCase().slice(0, 2);

  if (!E164_REGEX.test(e164Phone)) {
    return jsonResponse({ ok: false, error: "Invalid phone number format." }, 400, request, env, true);
  }
  if (!OTP_REGEX.test(code)) {
    return jsonResponse({ ok: false, error: "Enter the 6-digit verification code." }, 400, request, env, true);
  }
  if (!challengeToken) {
    return jsonResponse({ ok: false, error: "Verification session missing. Request a new code." }, 400, request, env, true);
  }

  const challenge = await verifyJwtHs256(challengeToken, env.AUTH_JWT_SECRET);
  if (!challenge || challenge.typ !== "otp_challenge" || challenge.phone !== e164Phone) {
    return jsonResponse(
      { ok: false, error: "This verification code expired or is invalid. Request a new code." },
      401,
      request,
      env,
      true
    );
  }

  const nowMs = Date.now();
  const kvKey = `otp:${challenge.jti}`;
  if (env.AUTH_KV) {
    const raw = await env.AUTH_KV.get(kvKey);
    if (!raw) {
      return jsonResponse(
        { ok: false, error: "This verification code was already used or expired. Request a new code." },
        401,
        request,
        env,
        true
      );
    }
    const record = JSON.parse(raw);
    if (record.attempts >= OTP_MAX_ATTEMPTS) {
      await env.AUTH_KV.delete(kvKey);
      return jsonResponse(
        { ok: false, error: "Too many incorrect attempts. Request a new code." },
        429,
        request,
        env,
        true
      );
    }
    const expectedHash = await computeOtpHash(env.AUTH_JWT_SECRET, challenge.jti, e164Phone, code);
    if (!timingSafeEqualString(expectedHash, record.otpHash)) {
      record.attempts += 1;
      const ttlRemaining = Math.max(30, record.exp - Math.floor(nowMs / 1000));
      if (record.attempts >= OTP_MAX_ATTEMPTS) {
        await env.AUTH_KV.delete(kvKey);
      } else {
        await env.AUTH_KV.put(kvKey, JSON.stringify(record), { expirationTtl: ttlRemaining });
      }
      return jsonResponse({ ok: false, error: "Incorrect verification code. Please try again." }, 401, request, env, true);
    }
    // Consume challenge atomically so the OTP cannot be replayed
    await env.AUTH_KV.delete(kvKey);
  } else {
    pruneMemoryMaps(nowMs);
    if (memoryConsumedChallenges.has(challenge.jti)) {
      return jsonResponse(
        { ok: false, error: "This verification code has already been used. Request a new code." },
        401,
        request,
        env,
        true
      );
    }
    const attemptEntry = memoryChallengeAttempts.get(challenge.jti) || {
      count: 0,
      exp: challenge.exp * 1000
    };
    if (attemptEntry.count >= OTP_MAX_ATTEMPTS) {
      return jsonResponse(
        { ok: false, error: "Too many incorrect attempts. Request a new code." },
        429,
        request,
        env,
        true
      );
    }
    const expectedHash = await computeOtpHash(env.AUTH_JWT_SECRET, challenge.jti, e164Phone, code);
    if (!timingSafeEqualString(expectedHash, challenge.otpHash)) {
      attemptEntry.count += 1;
      memoryChallengeAttempts.set(challenge.jti, attemptEntry);
      return jsonResponse({ ok: false, error: "Incorrect verification code. Please try again." }, 401, request, env, true);
    }
    memoryConsumedChallenges.set(challenge.jti, challenge.exp * 1000);
    memoryChallengeAttempts.delete(challenge.jti);
  }

  // If authenticated bearer is linking a phone, keep their existing UID
  const existingAuth = await authenticateBearer(request, env);
  let user;
  if (existingAuth && challenge.purpose === "LINK_PHONE") {
    user = sanitizePublicUser({
      ...existingAuth.user,
      phone: e164Phone,
      phoneVerified: true,
      countryIso: countryIso || existingAuth.user.countryIso
    });
    if (env.AUTH_KV) {
      await env.AUTH_KV.put(`user:uid:${user.uid}`, JSON.stringify({ ...user, updatedAt: nowMs }));
      await env.AUTH_KV.put(`user:phone:${e164Phone}`, user.uid);
    }
  } else {
    user = await getOrCreateUserForPhone(env, e164Phone, { displayName, countryIso });
  }

  const session = await issueAuthSession(env, user);
  return jsonResponse({ ok: true, user, ...session }, 200, request, env, true);
}

async function handleRegister(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse({ ok: false, error: "AUTH_JWT_SECRET is not configured." }, 503, request, env, true);
  }
  if (!env.AUTH_KV) {
    return jsonResponse(
      { ok: false, error: "Account registration requires the AUTH_KV namespace binding on Cloudflare." },
      503,
      request,
      env,
      true
    );
  }
  const parsed = await readJsonBody(request);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, true);
  }

  const email = String(parsed.data.email || "").trim().toLowerCase();
  const password = String(parsed.data.password || "");
  const displayName = String(parsed.data.displayName || "").trim().slice(0, 60);
  const countryIso = String(parsed.data.countryIso || "UG").trim().toUpperCase().slice(0, 2);

  if (!EMAIL_REGEX.test(email)) {
    return jsonResponse({ ok: false, error: "Enter a valid email address." }, 400, request, env, true);
  }
  if (password.length < 8 || password.length > 128) {
    return jsonResponse({ ok: false, error: "Password must be between 8 and 128 characters." }, 400, request, env, true);
  }

  const emailKey = `user:email:${email}`;
  if (await env.AUTH_KV.get(emailKey)) {
    return jsonResponse({ ok: false, error: "An account with this email already exists." }, 409, request, env, true);
  }

  const uid = `cf_${(await sha256Hex(`email:${email}`)).slice(0, 24)}`;
  const passwordHash = await hashPassword(password);
  const handleBase = email.split("@")[0].replace(/[^a-z0-9_]/gi, "").toLowerCase().slice(0, 14) || "elijah";
  const record = {
    uid,
    email,
    phone: "",
    phoneVerified: false,
    passwordHash,
    displayName: displayName || handleBase,
    handle: `@${handleBase}`,
    accountNumber: uid.slice(-10),
    countryIso,
    currencyCode: "UGX",
    createdAt: Date.now(),
    updatedAt: Date.now()
  };

  await env.AUTH_KV.put(`user:uid:${uid}`, JSON.stringify(record));
  await env.AUTH_KV.put(emailKey, uid);

  const user = sanitizePublicUser(record);
  const session = await issueAuthSession(env, user);
  return jsonResponse({ ok: true, user, ...session }, 201, request, env, true);
}

async function handleLogin(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse({ ok: false, error: "AUTH_JWT_SECRET is not configured." }, 503, request, env, true);
  }
  if (!env.AUTH_KV) {
    return jsonResponse(
      { ok: false, error: "Password login requires the AUTH_KV namespace binding on Cloudflare." },
      503,
      request,
      env,
      true
    );
  }
  const parsed = await readJsonBody(request);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, true);
  }

  const email = String(parsed.data.email || "").trim().toLowerCase();
  const password = String(parsed.data.password || "");
  if (!EMAIL_REGEX.test(email) || !password) {
    return jsonResponse({ ok: false, error: "Invalid email or password." }, 401, request, env, true);
  }

  const uid = await env.AUTH_KV.get(`user:email:${email}`);
  if (!uid) {
    return jsonResponse({ ok: false, error: "Invalid email or password." }, 401, request, env, true);
  }
  const raw = await env.AUTH_KV.get(`user:uid:${uid}`);
  if (!raw) {
    return jsonResponse({ ok: false, error: "Invalid email or password." }, 401, request, env, true);
  }
  const record = JSON.parse(raw);
  const ok = await verifyPassword(password, record.passwordHash);
  if (!ok) {
    return jsonResponse({ ok: false, error: "Invalid email or password." }, 401, request, env, true);
  }

  const user = sanitizePublicUser(record);
  const session = await issueAuthSession(env, user);
  return jsonResponse({ ok: true, user, ...session }, 200, request, env, true);
}

async function handleRefresh(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse({ ok: false, error: "AUTH_JWT_SECRET is not configured." }, 503, request, env, true);
  }
  const parsed = await readJsonBody(request);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, true);
  }
  const refreshToken = String(parsed.data.refreshToken || "").trim();
  const payload = await verifyJwtHs256(refreshToken, env.AUTH_JWT_SECRET);
  if (!payload || payload.typ !== "refresh") {
    return jsonResponse({ ok: false, error: "Session expired. Please sign in again." }, 401, request, env, true);
  }

  const rtHash = await sha256Hex(refreshToken);
  if (env.AUTH_KV) {
    const stored = await env.AUTH_KV.get(`rt:${rtHash}`);
    if (!stored) {
      return jsonResponse({ ok: false, error: "Session revoked. Please sign in again." }, 401, request, env, true);
    }
    await env.AUTH_KV.delete(`rt:${rtHash}`);
    const userRaw = await env.AUTH_KV.get(`user:uid:${payload.sub}`);
    const user = userRaw
      ? sanitizePublicUser(JSON.parse(userRaw))
      : sanitizePublicUser({ uid: payload.sub });
    const session = await issueAuthSession(env, user);
    return jsonResponse({ ok: true, user, ...session }, 200, request, env, true);
  }

  pruneMemoryMaps(Date.now());
  if (memoryRevokedTokens.has(rtHash)) {
    return jsonResponse({ ok: false, error: "Session revoked. Please sign in again." }, 401, request, env, true);
  }
  memoryRevokedTokens.set(rtHash, payload.exp * 1000);
  const user = sanitizePublicUser({ uid: payload.sub });
  const session = await issueAuthSession(env, user);
  return jsonResponse({ ok: true, user, ...session }, 200, request, env, true);
}

async function handleMe(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse({ ok: false, error: "AUTH_JWT_SECRET is not configured." }, 503, request, env, true);
  }
  const auth = await authenticateBearer(request, env);
  if (!auth) {
    return jsonResponse({ ok: false, error: "Authentication required." }, 401, request, env, true);
  }
  return jsonResponse({ ok: true, user: auth.user }, 200, request, env, true);
}

async function handleLogout(request, env) {
  const parsed = await readJsonBody(request);
  const refreshToken = parsed.data ? String(parsed.data.refreshToken || "").trim() : "";
  if (refreshToken) {
    const rtHash = await sha256Hex(refreshToken);
    if (env.AUTH_KV) {
      await env.AUTH_KV.delete(`rt:${rtHash}`);
    } else {
      memoryRevokedTokens.set(rtHash, Date.now() + REFRESH_TOKEN_TTL_SECONDS * 1000);
    }
  }
  return jsonResponse({ ok: true }, 200, request, env, true);
}

async function handleObPayCollect(request, env, url) {
  const secretKey = String(env.OBPAY_SECRET_KEY || "").trim();
  if (!secretKey) {
    return jsonResponse({ ok: false, error: "Payment service is not configured." }, 503, request, env, false);
  }
  const parsed = await readJsonBody(request, 8 * 1024);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, false);
  }
  const amount = Number(parsed.data.amount);
  const phone = String(parsed.data.phone_number || "").trim();
  const reference = String(parsed.data.reference || "").trim();
  if (!Number.isFinite(amount) || amount <= 0 || amount > 500_000_000) {
    return jsonResponse({ ok: false, error: "Invalid payment amount." }, 400, request, env, false);
  }
  if (!E164_REGEX.test(phone)) {
    return jsonResponse({ ok: false, error: "Invalid phone number." }, 400, request, env, false);
  }
  if (!reference || reference.length > 80) {
    return jsonResponse({ ok: false, error: "Invalid payment reference." }, 400, request, env, false);
  }

  const upstreamPayload = {
    amount,
    currency: String(parsed.data.currency || "UGX").toUpperCase().slice(0, 6),
    phone_number: phone,
    customer_name: String(parsed.data.customer_name || "Elijah Customer").slice(0, 100),
    customer_email: String(parsed.data.customer_email || "payments@elijah.app").slice(0, 120),
    reference,
    callback_url: `${url.origin}/webhook`
  };

  const resp = await fetch("https://obpay.online/api/public/v1/collect", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${secretKey}`,
      "Content-Type": "application/json",
      Accept: "application/json"
    },
    body: JSON.stringify(upstreamPayload)
  });
  const bodyText = await resp.text();
  return new Response(bodyText, {
    status: resp.status,
    headers: buildCorsHeaders(request, env, false)
  });
}

async function handleObPayWebhook(request, env) {
  const parsed = await readJsonBody(request, 64 * 1024);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, false);
  }
  if (env.GITHUB_TOKEN && env.GITHUB_OWNER && env.GITHUB_REPO) {
    await fetch(`https://api.github.com/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/dispatches`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${env.GITHUB_TOKEN}`,
        Accept: "application/vnd.github+json",
        "User-Agent": "elijah-cloudflare-worker",
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        event_type: env.GITHUB_EVENT_TYPE || "obpay_payment",
        client_payload: {
          verification_status: "unverified",
          received_at: new Date().toISOString(),
          payment_event: parsed.data,
          event: parsed.data
        }
      })
    });
  }
  return jsonResponse({ ok: true, verification_status: "unverified" }, 200, request, env, false);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const isAuthRoute = path.startsWith("/api/auth/");

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: buildCorsHeaders(request, env, isAuthRoute)
      });
    }

    if (path === "/health" && request.method === "GET") {
      return jsonResponse(
        {
          ok: true,
          service: "elijah-cloudflare-backend",
          authConfigured: hasJwtSecret(env),
          smsConfigured: hasSmsProvider(env),
          kvBound: Boolean(env.AUTH_KV),
          firebaseBridgeEnabled: Boolean(env.FIREBASE_SERVICE_ACCOUNT_JSON)
        },
        200,
        request,
        env,
        false
      );
    }

    if (request.method === "POST" && path === "/api/auth/send-code") {
      return handleSendCode(request, env);
    }
    if (request.method === "POST" && path === "/api/auth/verify-code") {
      return handleVerifyCode(request, env);
    }
    if (request.method === "POST" && path === "/api/auth/register") {
      return handleRegister(request, env);
    }
    if (request.method === "POST" && path === "/api/auth/login") {
      return handleLogin(request, env);
    }
    if (request.method === "POST" && path === "/api/auth/refresh") {
      return handleRefresh(request, env);
    }
    if (request.method === "GET" && path === "/api/auth/me") {
      return handleMe(request, env);
    }
    if (request.method === "POST" && path === "/api/auth/logout") {
      return handleLogout(request, env);
    }
    if (request.method === "POST" && path === "/api/collect") {
      return handleObPayCollect(request, env, url);
    }
    if (request.method === "POST" && path === "/webhook") {
      return handleObPayWebhook(request, env);
    }

    return jsonResponse({ ok: false, error: "Not found." }, 404, request, env, isAuthRoute);
  }
};
