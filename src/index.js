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
const GOOGLE_OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token";
const FIRESTORE_SCOPE = "https://www.googleapis.com/auth/datastore";
const CHECK_PHONE_MAX_PER_MIN = 20;

const E164_REGEX = /^\+[1-9][0-9]{6,14}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const OTP_REGEX = /^[0-9]{6}$/;
const DEFAULT_FIRESTORE_DATABASE_ID =
  "ai-studio-android-vibereel-352b9abf-ee0b-4b2c-85fe-93297031a0dd";
const FIREBASE_PROJECT_ID_REGEX = /^[a-z][a-z0-9-]{4,30}$/;
const FIRESTORE_DB_ID_REGEX = /^(\(default\)|[a-z][a-z0-9-]{3,62})$/;
const SAFE_DOC_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;

const textEncoder = new TextEncoder();
const textDecoder = new TextDecoder();

// Best-effort in-isolate memory fallback when AUTH_KV is not yet bound
const memoryConsumedChallenges = new Map();
const memoryChallengeAttempts = new Map();
const memorySendHistory = new Map();
const memoryCheckHistory = new Map();
const memoryRevokedTokens = new Map();
let cachedGoogleAccessToken = null;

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
  for (const [k, list] of memoryCheckHistory) {
    const filtered = list.filter((ts) => nowMs - ts < 60_000);
    if (filtered.length === 0) memoryCheckHistory.delete(k);
    else memoryCheckHistory.set(k, filtered);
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

function resolveFirestoreDatabaseId(env) {
  const candidate = String(env.FIREBASE_DATABASE_ID || DEFAULT_FIRESTORE_DATABASE_ID).trim();
  return FIRESTORE_DB_ID_REGEX.test(candidate) ? candidate : DEFAULT_FIRESTORE_DATABASE_ID;
}

function parseFirebaseServiceAccount(env) {
  const rawJson = String(env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim();
  if (!rawJson || rawJson.startsWith("replace_with")) return null;
  try {
    const sa = JSON.parse(rawJson);
    const projectId = String(env.FIREBASE_PROJECT_ID || sa.project_id || "").trim();
    if (!sa.client_email || !sa.private_key) return null;
    if (!FIREBASE_PROJECT_ID_REGEX.test(projectId)) return null;
    return {
      projectId,
      databaseId: resolveFirestoreDatabaseId(env),
      clientEmail: String(sa.client_email).trim(),
      privateKeyPem: String(sa.private_key)
    };
  } catch {
    return null;
  }
}

async function importServiceAccountKey(privateKeyPem) {
  const pemBody = privateKeyPem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const keyDer = Uint8Array.from(atob(pemBody), (c) => c.charCodeAt(0));
  return crypto.subtle.importKey(
    "pkcs8",
    keyDer.buffer,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
}

async function buildFirebaseCustomTokenIfConfigured(env, user) {
  const sa = parseFirebaseServiceAccount(env);
  if (!sa) return null;
  try {
    const privateKey = await importServiceAccountKey(sa.privateKeyPem);
    const nowSec = Math.floor(Date.now() / 1000);
    const header = stringToBase64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
    const payload = stringToBase64Url(
      JSON.stringify({
        iss: sa.clientEmail,
        sub: sa.clientEmail,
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

async function getFirebaseAccessToken(env) {
  const sa = parseFirebaseServiceAccount(env);
  if (!sa) return null;
  const nowMs = Date.now();
  if (
    cachedGoogleAccessToken &&
    cachedGoogleAccessToken.projectId === sa.projectId &&
    cachedGoogleAccessToken.clientEmail === sa.clientEmail &&
    cachedGoogleAccessToken.expiresAtMs - 60_000 > nowMs
  ) {
    return {
      token: cachedGoogleAccessToken.token,
      projectId: sa.projectId,
      databaseId: sa.databaseId
    };
  }

  const privateKey = await importServiceAccountKey(sa.privateKeyPem);
  const nowSec = Math.floor(nowMs / 1000);
  const header = stringToBase64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const payload = stringToBase64Url(
    JSON.stringify({
      iss: sa.clientEmail,
      sub: sa.clientEmail,
      aud: GOOGLE_OAUTH_TOKEN_URL,
      scope: FIRESTORE_SCOPE,
      iat: nowSec,
      exp: nowSec + 3600
    })
  );
  const signingInput = `${header}.${payload}`;
  const sigBuf = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    textEncoder.encode(signingInput)
  );
  const assertion = `${signingInput}.${bytesToBase64Url(new Uint8Array(sigBuf))}`;

  const form = new URLSearchParams({
    grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
    assertion
  });
  const resp = await fetch(GOOGLE_OAUTH_TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: form.toString()
  });
  if (!resp.ok) {
    throw new Error("Could not authenticate with Firebase Firestore.");
  }
  const data = await resp.json();
  if (!data || !data.access_token) {
    throw new Error("Firebase OAuth token response was incomplete.");
  }
  const expiresInSec = Number(data.expires_in || 3600);
  cachedGoogleAccessToken = {
    token: data.access_token,
    projectId: sa.projectId,
    clientEmail: sa.clientEmail,
    expiresAtMs: nowMs + Math.max(60, expiresInSec) * 1000
  };
  return { token: data.access_token, projectId: sa.projectId, databaseId: sa.databaseId };
}

function normalizePhoneTail(raw) {
  const digits = String(raw || "").replace(/\D/g, "");
  return digits.length >= 6 ? digits.slice(-9) : "";
}

function phoneLookupKey(raw) {
  const tail = normalizePhoneTail(raw);
  return tail.length >= 6 ? `p_${tail}` : "";
}

function accountLookupKey(raw) {
  const slug = String(raw || "").trim().toLowerCase().replace(/[^a-z0-9]/g, "").slice(0, 24);
  return slug.length >= 4 ? `a_${slug}` : "";
}

function handleLookupKey(raw) {
  const slug = String(raw || "").trim().replace(/^@/, "").toLowerCase().replace(/[^a-z0-9]/g, "").slice(0, 32);
  return slug.length >= 2 ? `h_${slug}` : "";
}

function firestoreDocUrl(projectId, collection, docId, updateMaskFields = [], databaseId = DEFAULT_FIRESTORE_DATABASE_ID) {
  if (!FIREBASE_PROJECT_ID_REGEX.test(projectId)) {
    throw new Error("Invalid Firebase project ID.");
  }
  const safeDbId = FIRESTORE_DB_ID_REGEX.test(databaseId) ? databaseId : DEFAULT_FIRESTORE_DATABASE_ID;
  if (!SAFE_DOC_ID_REGEX.test(collection) || !SAFE_DOC_ID_REGEX.test(docId)) {
    throw new Error("Invalid Firestore document path.");
  }
  const base = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/${encodeURIComponent(safeDbId)}/documents/${encodeURIComponent(collection)}/${encodeURIComponent(docId)}`;
  if (!updateMaskFields || updateMaskFields.length === 0) return base;
  const params = new URLSearchParams();
  for (const field of updateMaskFields) {
    params.append("updateMask.fieldPaths", field);
  }
  return `${base}?${params.toString()}`;
}

function fromFirestoreFields(doc) {
  const fields = (doc && doc.fields) || {};
  const out = {};
  for (const [k, v] of Object.entries(fields)) {
    if (!v || typeof v !== "object") continue;
    if ("stringValue" in v) out[k] = v.stringValue;
    else if ("booleanValue" in v) out[k] = v.booleanValue;
    else if ("integerValue" in v) out[k] = Number(v.integerValue);
    else if ("doubleValue" in v) out[k] = Number(v.doubleValue);
    else if ("timestampValue" in v) out[k] = v.timestampValue;
    else if ("nullValue" in v) out[k] = null;
  }
  return out;
}

function toFirestoreValue(val) {
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    return Number.isInteger(val) ? { integerValue: String(val) } : { doubleValue: val };
  }
  return { stringValue: String(val) };
}

function toFirestoreFields(obj, timestampFields = []) {
  const tsSet = new Set(timestampFields);
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v === undefined) continue;
    if (tsSet.has(k)) {
      fields[k] = { timestampValue: String(v) };
    } else {
      fields[k] = toFirestoreValue(v);
    }
  }
  return fields;
}

async function firestoreGetDoc(auth, collection, docId) {
  const url = firestoreDocUrl(auth.projectId, collection, docId, [], auth.databaseId);
  const resp = await fetch(url, {
    method: "GET",
    headers: { Authorization: `Bearer ${auth.token}` }
  });
  if (resp.status === 404) {
    const errText = await resp.text().catch(() => "");
    if (/database.*does not exist/i.test(errText)) {
      throw new Error(`Firestore database not found (${auth.databaseId}).`);
    }
    return null;
  }
  if (!resp.ok) {
    throw new Error(`Could not query Firebase Firestore (HTTP ${resp.status}).`);
  }
  const doc = await resp.json();
  return fromFirestoreFields(doc);
}

async function firestorePatchDoc(auth, collection, docId, data, { timestampFields = [], updateMaskFields = [] } = {}) {
  const url = firestoreDocUrl(auth.projectId, collection, docId, updateMaskFields, auth.databaseId);
  const resp = await fetch(url, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${auth.token}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({ fields: toFirestoreFields(data, timestampFields) })
  });
  if (!resp.ok) {
    const errText = await resp.text().catch(() => "");
    const err = new Error(`Could not save user record to Firebase Firestore (HTTP ${resp.status}).`);
    err.status = resp.status;
    err.detail = errText.slice(0, 200);
    throw err;
  }
  const doc = await resp.json();
  return fromFirestoreFields(doc);
}

async function firestoreDeleteDoc(auth, collection, docId) {
  const url = firestoreDocUrl(auth.projectId, collection, docId, [], auth.databaseId);
  const resp = await fetch(url, {
    method: "DELETE",
    headers: { Authorization: `Bearer ${auth.token}` }
  });
  if (resp.status === 404) return false;
  if (!resp.ok) {
    const err = new Error(`Could not delete record from Firebase Firestore (HTTP ${resp.status}).`);
    err.status = resp.status;
    throw err;
  }
  return true;
}

async function findPhoneInFirestore(env, e164Phone) {
  const auth = await getFirebaseAccessToken(env);
  if (!auth) {
    return { configured: false, exists: false, user: null, auth: null };
  }
  const key = phoneLookupKey(e164Phone);
  if (!key) {
    return { configured: true, exists: false, user: null, auth };
  }
  const lookup = await firestoreGetDoc(auth, "user_lookup", key);
  if (!lookup || !lookup.ownerUid) {
    return { configured: true, exists: false, user: null, auth };
  }
  const profile = await firestoreGetDoc(auth, "users", String(lookup.ownerUid));
  const acctNum = String(lookup.accountNumber || normalizeAccountNumberFromPhone(e164Phone));
  const inferred = inferCountryFromPhone(e164Phone, "UG");
  return {
    configured: true,
    exists: true,
    auth,
    user: sanitizePublicUser({
      uid: String(lookup.ownerUid),
      phone: e164Phone,
      email: "",
      phoneVerified: true,
      displayName: String((profile && profile.displayName) || lookup.displayName || "Member"),
      handle: String((profile && profile.handle) || lookup.handle || `@elijah_${acctNum.slice(-6)}`),
      accountNumber: acctNum,
      countryIso: inferred.iso,
      currencyCode: inferred.currency
    })
  };
}

async function saveUserToFirestore(env, user, { authOverride = null, isNewUser = false } = {}) {
  const auth = authOverride || (await getFirebaseAccessToken(env));
  if (!auth) return { synced: false };

  const nowIso = new Date().toISOString();
  const cleanName = String(user.displayName || "Member").trim().slice(0, 50) || "Member";
  const rawHandle = String(user.handle || "").trim();
  const cleanHandle = (
    rawHandle
      ? rawHandle.startsWith("@")
        ? rawHandle
        : `@${rawHandle}`
      : `@elijah_${String(user.accountNumber || user.uid).slice(-6)}`
  ).slice(0, 32);
  const cleanAccount = String(user.accountNumber || "").trim().slice(0, 40);

  // Check if profile doc already exists so we never clobber followers, lab tier, or bio
  const existingProfile = isNewUser ? null : await firestoreGetDoc(auth, "users", user.uid);
  if (!existingProfile) {
    await firestorePatchDoc(
      auth,
      "users",
      user.uid,
      {
        userId: user.uid,
        handle: cleanHandle,
        displayName: cleanName,
        bio: "",
        avatarUrl: "",
        lookupPhone: user.phone || "",
        followersCount: 0,
        followingCount: 0,
        totalLikesCount: 0,
        labAccessTier: "NONE",
        labAccessExpiresAt: 0,
        createdAt: nowIso,
        updatedAt: nowIso
      },
      { timestampFields: ["createdAt", "updatedAt"] }
    );
  } else {
    const patch = { updatedAt: nowIso };
    const mask = ["updatedAt"];
    if (user.phone) {
      patch.lookupPhone = user.phone;
      mask.push("lookupPhone");
    }
    if (user.displayName && !existingProfile.displayName) {
      patch.displayName = cleanName;
      mask.push("displayName");
    }
    await firestorePatchDoc(auth, "users", user.uid, patch, {
      timestampFields: ["updatedAt"],
      updateMaskFields: mask
    });
  }

  // Upsert normalized lookup documents matching UserLookupHelper.kt
  const lookupWrites = [];
  const pKey = phoneLookupKey(user.phone);
  if (pKey) {
    lookupWrites.push({ key: pKey, kind: "PHONE" });
  }
  const aKey = accountLookupKey(cleanAccount);
  if (aKey) {
    lookupWrites.push({ key: aKey, kind: "ACCOUNT_ID" });
  }
  const hKey = handleLookupKey(cleanHandle);
  if (hKey) {
    lookupWrites.push({ key: hKey, kind: "HANDLE" });
  }

  for (const entry of lookupWrites) {
    await firestorePatchDoc(
      auth,
      "user_lookup",
      entry.key,
      {
        lookupKey: entry.key,
        kind: entry.kind,
        ownerUid: user.uid,
        displayName: cleanName.slice(0, 80),
        handle: cleanHandle.slice(0, 40),
        accountNumber: cleanAccount,
        verified: true,
        updatedAt: nowIso
      },
      { timestampFields: ["updatedAt"] }
    );
  }

  return { synced: true };
}

async function checkPhoneRateLimit(env, request, e164Phone, nowMs) {
  const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
  const key = `rl:chk:${await sha256Hex(`${clientIp}:${e164Phone}`)}`;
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
    timestamps = memoryCheckHistory.get(key) || [];
  }
  const recent = timestamps.filter((ts) => nowMs - ts < 60_000);
  if (recent.length >= CHECK_PHONE_MAX_PER_MIN) {
    return false;
  }
  recent.push(nowMs);
  if (env.AUTH_KV) {
    await env.AUTH_KV.put(key, JSON.stringify(recent), { expirationTtl: 60 });
  } else {
    memoryCheckHistory.set(key, recent);
  }
  return true;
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

async function handlePhoneRegister(request, env) {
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
  const displayName = String(parsed.data.displayName || "").trim().slice(0, 60);
  const countryIso = String(parsed.data.countryIso || "").trim().toUpperCase().slice(0, 2);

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
  const allowed = await checkPhoneRateLimit(env, request, e164Phone, nowMs);
  if (!allowed) {
    return jsonResponse(
      { ok: false, error: "Too many attempts right now. Please wait a minute and try again." },
      429,
      request,
      env,
      true
    );
  }

  let fbLookup = { configured: false, exists: false, user: null, auth: null };
  try {
    fbLookup = await findPhoneInFirestore(env, e164Phone);
  } catch {
    return jsonResponse(
      { ok: false, error: "Could not check Firebase right now. Please try again." },
      502,
      request,
      env,
      true
    );
  }

  if (!fbLookup.configured && !env.AUTH_KV) {
    return jsonResponse(
      {
        ok: false,
        error: "Configure FIREBASE_SERVICE_ACCOUNT_JSON on the Cloudflare Worker to check and save phone numbers."
      },
      503,
      request,
      env,
      true
    );
  }

  // Strictly block duplicates so no one can take over an existing account without verification
  if (fbLookup.configured && fbLookup.exists) {
    return jsonResponse(
      {
        ok: false,
        code: "PHONE_ALREADY_EXISTS",
        error: "This phone number is already registered. Please enter another phone number."
      },
      409,
      request,
      env,
      true
    );
  }

  if (env.AUTH_KV) {
    const existingKvUid = await env.AUTH_KV.get(`user:phone:${e164Phone}`);
    if (existingKvUid) {
      return jsonResponse(
        {
          ok: false,
          code: "PHONE_ALREADY_EXISTS",
          error: "This phone number is already registered. Please enter another phone number."
        },
        409,
        request,
        env,
        true
      );
    }
  }

  // Phone is new: create account and save directly to Firebase Firestore (and KV if bound)
  const user = await getOrCreateUserForPhone(env, e164Phone, { displayName, countryIso });
  let firebaseSynced = false;
  if (fbLookup.configured) {
    try {
      const res = await saveUserToFirestore(env, user, { authOverride: fbLookup.auth, isNewUser: true });
      firebaseSynced = res.synced;
    } catch (err) {
      const statusSuffix = err && err.status ? ` (HTTP ${err.status})` : "";
      return jsonResponse(
        {
          ok: false,
          error: `Could not save your phone number to Firebase right now${statusSuffix}. Please try again.`
        },
        502,
        request,
        env,
        true
      );
    }
  }

  const session = await issueAuthSession(env, user);
  return jsonResponse(
    {
      ok: true,
      user,
      firebaseSynced,
      accountAction: firebaseSynced ? "NEW_SAVED" : "LOCAL_ONLY",
      ...session
    },
    201,
    request,
    env,
    true
  );
}

async function handleCheckPhone(request, env) {
  const parsed = await readJsonBody(request);
  if (parsed.error) {
    return jsonResponse({ ok: false, error: parsed.error }, parsed.status, request, env, true);
  }
  const e164Phone = String(parsed.data.phone || "").trim();
  if (!E164_REGEX.test(e164Phone)) {
    return jsonResponse(
      { ok: false, error: "Enter a valid phone number in international format (e.g. +256732884216)." },
      400,
      request,
      env,
      true
    );
  }
  const allowed = await checkPhoneRateLimit(env, request, e164Phone, Date.now());
  if (!allowed) {
    return jsonResponse(
      { ok: false, error: "Too many checks right now. Please wait a minute." },
      429,
      request,
      env,
      true
    );
  }

  try {
    const fb = await findPhoneInFirestore(env, e164Phone);
    if (fb.configured) {
      return jsonResponse(
        {
          ok: true,
          maskedPhone: maskPhone(e164Phone),
          exists: fb.exists,
          firebaseConfigured: true,
          source: "firebase"
        },
        200,
        request,
        env,
        true
      );
    }
  } catch {
    return jsonResponse(
      { ok: false, error: "Unable to check Firebase right now. Please try again." },
      502,
      request,
      env,
      true
    );
  }

  if (env.AUTH_KV) {
    const kvUid = await env.AUTH_KV.get(`user:phone:${e164Phone}`);
    return jsonResponse(
      {
        ok: true,
        maskedPhone: maskPhone(e164Phone),
        exists: Boolean(kvUid),
        firebaseConfigured: false,
        source: "cloudflare_kv"
      },
      200,
      request,
      env,
      true
    );
  }

  return jsonResponse(
    {
      ok: true,
      maskedPhone: maskPhone(e164Phone),
      exists: false,
      firebaseConfigured: false,
      source: "unconfigured"
    },
    200,
    request,
    env,
    true
  );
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

  // Check Firebase Firestore first: reuse existing user if saved, else create and save to Firebase
  const existingAuth = await authenticateBearer(request, env);
  let user;
  let accountAction = "LOCAL_ONLY";
  let firebaseSynced = false;

  let fbLookup = { configured: false, exists: false, user: null, auth: null };
  try {
    fbLookup = await findPhoneInFirestore(env, e164Phone);
  } catch {
    return jsonResponse(
      { ok: false, error: "Could not verify phone record in Firebase right now. Please try again." },
      502,
      request,
      env,
      true
    );
  }

  if (existingAuth && challenge.purpose === "LINK_PHONE") {
    user = sanitizePublicUser({
      ...existingAuth.user,
      phone: e164Phone,
      phoneVerified: true,
      countryIso: countryIso || existingAuth.user.countryIso
    });
    accountAction = "LINKED";
    if (env.AUTH_KV) {
      await env.AUTH_KV.put(`user:uid:${user.uid}`, JSON.stringify({ ...user, updatedAt: nowMs }));
      await env.AUTH_KV.put(`user:phone:${e164Phone}`, user.uid);
    }
    if (fbLookup.configured) {
      try {
        const res = await saveUserToFirestore(env, user, { authOverride: fbLookup.auth, isNewUser: false });
        firebaseSynced = res.synced;
      } catch {
        return jsonResponse(
          { ok: false, error: "Phone verified, but saving to Firebase failed. Please try again." },
          502,
          request,
          env,
          true
        );
      }
    }
  } else if (fbLookup.configured && fbLookup.exists && fbLookup.user) {
    // Number is already saved in Firebase — reuse the existing account
    user = sanitizePublicUser({
      ...fbLookup.user,
      displayName: displayName || fbLookup.user.displayName,
      countryIso: countryIso || fbLookup.user.countryIso,
      phoneVerified: true
    });
    accountAction = "EXISTING_FOUND";
    if (env.AUTH_KV) {
      await env.AUTH_KV.put(`user:uid:${user.uid}`, JSON.stringify({ ...user, updatedAt: nowMs }));
      await env.AUTH_KV.put(`user:phone:${e164Phone}`, user.uid);
    }
    try {
      const res = await saveUserToFirestore(env, user, { authOverride: fbLookup.auth, isNewUser: false });
      firebaseSynced = res.synced;
    } catch {
      firebaseSynced = false;
    }
  } else {
    // Number is NOT saved yet — create in Cloudflare & save to Firebase Firestore
    user = await getOrCreateUserForPhone(env, e164Phone, { displayName, countryIso });
    if (fbLookup.configured) {
      try {
        const res = await saveUserToFirestore(env, user, { authOverride: fbLookup.auth, isNewUser: true });
        firebaseSynced = res.synced;
        accountAction = "NEW_SAVED";
      } catch {
        return jsonResponse(
          { ok: false, error: "Could not save your new account to Firebase right now. Please try again." },
          502,
          request,
          env,
          true
        );
      }
    } else {
      accountAction = "LOCAL_ONLY";
    }
  }

  const session = await issueAuthSession(env, user);
  return jsonResponse(
    { ok: true, user, firebaseSynced, accountAction, ...session },
    200,
    request,
    env,
    true
  );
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
  let firebaseSynced = false;
  if (parseFirebaseServiceAccount(env)) {
    try {
      const res = await saveUserToFirestore(env, user, { isNewUser: true });
      firebaseSynced = res.synced;
    } catch {
      firebaseSynced = false;
    }
  }
  const session = await issueAuthSession(env, user);
  return jsonResponse(
    {
      ok: true,
      user,
      firebaseSynced,
      accountAction: firebaseSynced ? "NEW_SAVED" : "LOCAL_ONLY",
      ...session
    },
    201,
    request,
    env,
    true
  );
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

async function handleDeleteAccount(request, env) {
  if (!hasJwtSecret(env)) {
    return jsonResponse({ ok: false, error: "AUTH_JWT_SECRET is not configured." }, 503, request, env, true);
  }
  const auth = await authenticateBearer(request, env);
  if (!auth) {
    return jsonResponse({ ok: false, error: "Authentication required." }, 401, request, env, true);
  }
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

  const user = auth.user;
  if (env.AUTH_KV) {
    await env.AUTH_KV.delete(`user:uid:${user.uid}`);
    if (user.phone) await env.AUTH_KV.delete(`user:phone:${user.phone}`);
    if (user.email) await env.AUTH_KV.delete(`user:email:${String(user.email).toLowerCase()}`);
  }

  let firebaseDeleted = false;
  const fbAuth = await getFirebaseAccessToken(env);
  if (fbAuth) {
    try {
      const lookupKeys = [
        phoneLookupKey(user.phone),
        accountLookupKey(user.accountNumber),
        handleLookupKey(user.handle)
      ].filter(Boolean);
      for (const key of lookupKeys) {
        const existing = await firestoreGetDoc(fbAuth, "user_lookup", key);
        if (existing && String(existing.ownerUid || "") === user.uid) {
          await firestoreDeleteDoc(fbAuth, "user_lookup", key);
        }
      }
      await firestoreDeleteDoc(fbAuth, "users", user.uid);
      firebaseDeleted = true;
    } catch (err) {
      const statusSuffix = err && err.status ? ` (HTTP ${err.status})` : "";
      return jsonResponse(
        { ok: false, error: `Could not delete account from Firebase${statusSuffix}.` },
        502,
        request,
        env,
        true
      );
    }
  }

  return jsonResponse({ ok: true, deletedUid: user.uid, firebaseDeleted }, 200, request, env, true);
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
      const fbConfig = parseFirebaseServiceAccount(env);
      const hasFirebase = Boolean(fbConfig);
      return jsonResponse(
        {
          ok: true,
          service: "elijah-auth-worker",
          authConfigured: hasJwtSecret(env),
          smsConfigured: hasSmsProvider(env),
          kvBound: Boolean(env.AUTH_KV),
          firebaseFirestoreEnabled: hasFirebase,
          firebaseBridgeEnabled: hasFirebase,
          firebaseDatabaseId: resolveFirestoreDatabaseId(env)
        },
        200,
        request,
        env,
        false
      );
    }

    if (request.method === "POST" && path === "/api/auth/phone-register") {
      return handlePhoneRegister(request, env);
    }
    if (request.method === "POST" && path === "/api/auth/check-phone") {
      return handleCheckPhone(request, env);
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
    if (request.method === "POST" && path === "/api/auth/delete-account") {
      return handleDeleteAccount(request, env);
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
