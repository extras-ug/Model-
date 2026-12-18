# Elijah Cloudflare Workers (Auth & OBPay)

This project uses **two separate Cloudflare Workers**:
- **Payments Worker (existing, untouched):** `https://floral-smoke-e09a.elijahnabimanya80.workers.dev` (handles OBPay `/api/collect` & `/webhook`).
- **Auth & Verification Worker (new, `wrangler.toml` -> `model`, `https://model.elijahnabimanya80.workers.dev`):**
  - `GET /health` — health check (reports auth, SMS, KV, and Firebase Firestore status).
  - `POST /api/auth/phone-register` — **no-SMS phone registration:** checks Firebase Firestore (`user_lookup/p_*`); returns `409` asking for another number if already registered, otherwise saves the new user & lookup records to Firebase and signs in.
  - `POST /api/auth/check-phone` — checks Firebase Firestore (`user_lookup/p_*`) to see whether a phone number is already saved (rate-limited).
  - `POST /api/auth/send-code` — *(optional SMS)* sends a 6-digit phone verification OTP via SMS (rate-limited, hashed challenge token).
  - `POST /api/auth/verify-code` — verifies the OTP, **checks Firebase Firestore** for the number (reuses existing user if saved, else saves `/users/{uid}` and `/user_lookup/*` in Firebase), and issues signed JWTs + a Firebase Custom Token.
  - `POST /api/auth/register` — registers an email/password account (PBKDF2-SHA256 hash) and syncs to Firebase Firestore.
  - `POST /api/auth/login` — signs in an email/password account.
  - `POST /api/auth/refresh` — rotates a refresh token and issues a fresh access token.
  - `GET /api/auth/me` — returns the authenticated user profile for a valid bearer token.
  - `POST /api/auth/logout` — revokes the active refresh token.

## 1. Deploy the new Auth Worker (`elijah-auth-worker`)

This does **not** overwrite `floral-smoke-e09a.elijahnabimanya80.workers.dev`.

1. Optional for persistent KV rate limits & email/password accounts: create a KV namespace (`npx wrangler kv namespace create AUTH_KV`) and uncomment `[[kv_namespaces]]` in `wrangler.toml`.
2. Deploy from the project root:

   ```bash
   npm install
   npx wrangler login
   npx wrangler secret put AUTH_JWT_SECRET
   # Required for checking/saving phone numbers in Firebase Firestore + Custom Tokens:
   npx wrangler secret put FIREBASE_SERVICE_ACCOUNT_JSON
   # Configure ONE SMS provider:
   npx wrangler secret put AFRICASTALKING_API_KEY
   npx wrangler secret put AFRICASTALKING_USERNAME
   # (Or TWILIO_ACCOUNT_SID / TWILIO_AUTH_TOKEN / TWILIO_FROM_NUMBER, or SMS_WEBHOOK_URL)
   npx wrangler deploy
   ```

3. Copy the new deployed Worker URL (e.g. `https://elijah-auth-worker.<your-subdomain>.workers.dev`) and add it to the **AI Studio Secrets panel** as:
   `CLOUDFLARE_AUTH_WORKER_URL`

## 2. Required secrets on `elijah-auth-worker`

Set these as Worker secrets (not plain text variables):

- `AUTH_JWT_SECRET`: a strong random secret (32+ bytes) used to sign JWT access tokens and OTP challenges.
- `FIREBASE_SERVICE_ACCOUNT_JSON`: Firebase service account JSON (used by the Worker to check whether a phone number is already saved in Firestore, save new verified users, and mint Firebase Custom Tokens for app sync).
- **One SMS delivery provider** (for phone OTP codes):
  - Africa's Talking: `AFRICASTALKING_API_KEY`, `AFRICASTALKING_USERNAME` (and optional `AFRICASTALKING_SENDER_ID`).
  - Twilio: `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER`.
  - Custom HTTPS webhook: `SMS_WEBHOOK_URL` (and optional `SMS_WEBHOOK_SECRET`).

Never commit real keys to GitHub or put them in the Android app or browser JavaScript.

## 2b. Verify Worker locally

```bash
node --test tests/worker.test.mjs
```


## 3. Create a collection request

Send a POST request to:

`https://YOUR-WORKER-URL/api/collect`

Example JSON:

```json
{
  "amount": 1000,
  "currency": "UGX",
  "phone_number": "+256700000000",
  "customer_name": "Test Customer",
  "customer_email": "customer@example.com",
  "reference": "ORDER-1001"
}
```

The Worker sends this to OBPay:

`POST https://obpay.online/api/public/v1/collect`

It adds the callback URL automatically:

`https://YOUR-WORKER-URL/webhook`

The phone number must be in international format. Replace the example number with the customer's valid number.

## 4. GitHub event

The Worker sends a `repository_dispatch` event to:

`https://api.github.com/repos/extras-ug/model/dispatches`

Event type: `obpay_payment`

The example workflow at `.github/workflows/obpay-payment-event.yml` demonstrates receiving the event.

## 5. Critical payment verification warning

The exact OBPay webhook signature scheme, callback authenticity mechanism, and payment-status verification endpoint have not been confirmed from the information available when this package was prepared.

Therefore, the Worker deliberately labels forwarded callbacks `verification_status: unverified`. A callback's `status` field alone must not be treated as proof of payment. Before fulfilling an order, verify the transaction with OBPay using its documented server-side verification method. Add signature verification as soon as OBPay supplies its official signing/verification documentation.

## 6. Test

Health check:

```bash
curl https://YOUR-WORKER-URL/health
```

Collection request:

```bash
curl -X POST https://YOUR-WORKER-URL/api/collect \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 1000,
    "currency": "UGX",
    "phone_number": "+256700000000",
    "customer_name": "Test Customer",
    "reference": "ORDER-1001"
  }'
```

Do not use a real payment until the OBPay callback and verification process has been tested with OBPay.
