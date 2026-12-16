# Elijah OBPay Cloudflare Worker

This Worker provides:
- `GET /health` — health check.
- `POST /api/collect` — securely proxies a collection request to OBPay.
- `POST /webhook` — receives an OBPay callback and forwards it to GitHub using `repository_dispatch`.

The Worker is designed for the flow:

`Your app -> Cloudflare Worker -> OBPay`

`OBPay -> Cloudflare Worker webhook -> GitHub repository_dispatch -> GitHub Actions`

## 1. Deploy from the Cloudflare dashboard

1. Create a Worker in Cloudflare Workers & Pages.
2. Deploy a basic Worker once, or connect this GitHub repository to Workers Builds.
3. For command-line deployment, install Node.js, then run:

   ```bash
   npm install
   npx wrangler login
   npx wrangler secret put OBPAY_SECRET_KEY
   npx wrangler secret put GITHUB_TOKEN
   npx wrangler deploy
   ```

4. In `wrangler.toml`, check `GITHUB_OWNER`, `GITHUB_REPO`, and `ALLOWED_ORIGIN`.
5. Use your deployed Worker URL, for example:
   `https://elijah-obpay-worker.<your-subdomain>.workers.dev`

## 2. Required secrets

Set these as Worker secrets (not plain text variables):

- `OBPAY_SECRET_KEY`: your OBPay API secret key.
- `GITHUB_TOKEN`: a GitHub fine-grained personal access token restricted to `extras-ug/model`, with **Contents: Read and write** permission so it can call the repository dispatch API.

Never commit real keys to GitHub or put them in browser JavaScript.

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
