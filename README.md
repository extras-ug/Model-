# Elijah Cloudflare Worker (Auth, Verification & OBPay)

This Worker provides:
- `GET /health` — health check.
- `POST /api/auth/send-code` — sends a 6-digit phone verification OTP via SMS (rate-limited, hashed challenge token).
- `POST /api/auth/verify-code` — verifies a 6-digit OTP and issues signed access/refresh tokens (with replay protection).
- `POST /api/auth/register` — registers an email/password account (PBKDF2-SHA256 salted password hash).
- `POST /api/auth/login` — signs in an email/password account and issues signed access/refresh tokens.
- `POST /api/auth/refresh` — rotates a refresh token and issues a fresh access token.
- `GET /api/auth/me` — returns the authenticated user profile for a valid bearer token.
- `POST /api/auth/logout` — revokes the active refresh token.
- `POST /api/collect` — securely proxies a collection request to OBPay.
- `POST /webhook` — receives an OBPay callback and forwards it to GitHub using `repository_dispatch`.

The Worker is designed for the flows:

`Your app -> Cloudflare Worker (/api/auth/*) -> SMS provider`

`Your app -> Cloudflare Worker -> OBPay`

`OBPay -> Cloudflare Worker webhook -> GitHub repository_dispatch -> GitHub Actions`

## 1. Deploy from the Cloudflare dashboard or CLI

1. Create a Worker in Cloudflare Workers & Pages (or update your existing Worker).
2. Optional but recommended for persistent auth & OTP replay protection: create a KV namespace (`npx wrangler kv namespace create AUTH_KV`) and uncomment the `[[kv_namespaces]]` binding in `wrangler.toml`.
3. For command-line deployment, install Node.js, then run:

   ```bash
   npm install
   npx wrangler login
   npx wrangler secret put AUTH_JWT_SECRET
   # Configure at least one SMS provider:
   npx wrangler secret put AFRICASTALKING_API_KEY
   npx wrangler secret put AFRICASTALKING_USERNAME
   # (Or TWILIO_ACCOUNT_SID / TWILIO_AUTH_TOKEN / TWILIO_FROM_NUMBER, or SMS_WEBHOOK_URL)
   # Existing OBPay secrets:
   npx wrangler secret put OBPAY_SECRET_KEY
   npx wrangler secret put GITHUB_TOKEN
   # Optional: enable Firestore cloud sync via Firebase Custom Tokens
   npx wrangler secret put FIREBASE_SERVICE_ACCOUNT_JSON
   npx wrangler deploy
   ```

4. In `wrangler.toml`, check `GITHUB_OWNER`, `GITHUB_REPO`, and `ALLOWED_ORIGIN` (set an exact origin for web clients; leave empty for native-only Android calls).
5. Use your deployed Worker URL, for example:
   `https://floral-smoke-e09a.elijahnabimanya80.workers.dev`

## 2. Required secrets

Set these as Worker secrets (not plain text variables):

- `AUTH_JWT_SECRET`: a strong random secret (32+ bytes) used to sign JWT access tokens and OTP challenges.
- **One SMS delivery provider** (for phone OTP codes):
  - Africa's Talking: `AFRICASTALKING_API_KEY`, `AFRICASTALKING_USERNAME` (and optional `AFRICASTALKING_FROM`).
  - Twilio: `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER`.
  - Custom HTTPS webhook: `SMS_WEBHOOK_URL` (and optional `SMS_WEBHOOK_TOKEN`).
- `OBPAY_SECRET_KEY`: your OBPay API secret key.
- `GITHUB_TOKEN`: a GitHub fine-grained personal access token restricted to `extras-ug/model`, with **Contents: Read and write** permission so it can call the repository dispatch API.
- `FIREBASE_SERVICE_ACCOUNT_JSON` *(optional)*: Firebase service account JSON so verified Cloudflare users automatically receive a Firebase Custom Token for Firestore cloud sync.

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
