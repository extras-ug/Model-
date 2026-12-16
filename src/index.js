
const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store"
};

function json(data, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...JSON_HEADERS, ...extraHeaders }
  });
}

function corsHeaders(request, env) {
  const origin = request.headers.get("Origin") || "";
  const allowed = env.ALLOWED_ORIGIN || "*";
  const permitted = allowed === "*" || origin === allowed;

  return {
    "access-control-allow-origin":
      permitted ? (allowed === "*" ? "*" : origin) : "null",
    "access-control-allow-methods": "GET, POST, OPTIONS",
    "access-control-allow-headers":
      "Content-Type, Authorization",
    "access-control-max-age": "86400",
    "vary": "Origin"
  };
}

function isValidReference(value) {
  return (
    typeof value === "string" &&
    value.length >= 3 &&
    value.length <= 100 &&
    /^[A-Za-z0-9._:-]+$/.test(value)
  );
}

async function readJson(request, maxBytes = 64 * 1024) {
  const declared = Number(
    request.headers.get("content-length") || 0
  );

  if (declared > maxBytes) {
    throw new Error("Request body is too large");
  }

  const text = await request.text();

  if (new TextEncoder().encode(text).length > maxBytes) {
    throw new Error("Request body is too large");
  }

  try {
    return JSON.parse(text);
  } catch {
    throw new Error("Request body must be valid JSON");
  }
}

// PAYMENT COLLECTION
async function collectPayment(request, env) {
  if (!env.OBPAY_SECRET_KEY) {
    return json({
      error: "Server payment configuration is incomplete"
    }, 500);
  }

  let body;

  try {
    body = await readJson(request);
  } catch (error) {
    return json({ error: error.message }, 400);
  }

  const amount = Number(body.amount);
  const currency = String(body.currency || "UGX").toUpperCase();
  const phone = String(body.phone_number || "").trim();
  const reference = String(body.reference || "").trim();

  if (!Number.isFinite(amount) || amount <= 0) {
    return json({
      error: "amount must be a positive number"
    }, 400);
  }

  if (!/^[A-Z]{3}$/.test(currency)) {
    return json({
      error: "currency must be a 3-letter currency code"
    }, 400);
  }

  if (!/^\+[1-9]\d{7,14}$/.test(phone)) {
    return json({
      error: "phone_number must be in international format"
    }, 400);
  }

  if (!isValidReference(reference)) {
    return json({
      error: "Invalid payment reference"
    }, 400);
  }

  const callbackUrl = new URL(
    "/webhook",
    new URL(request.url).origin
  ).toString();

  const payload = {
    amount,
    currency,
    phone_number: phone,
    customer_name: body.customer_name
      ? String(body.customer_name).slice(0, 120)
      : undefined,
    customer_email: body.customer_email
      ? String(body.customer_email).slice(0, 254)
      : undefined,
    reference,
    callback_url: callbackUrl
  };

  try {
    const upstream = await fetch(
      "https://obpay.online/api/public/v1/collect",
      {
        method: "POST",
        headers: {
          "authorization": `Bearer ${env.OBPAY_SECRET_KEY}`,
          "content-type": "application/json",
          "accept": "application/json"
        },
        body: JSON.stringify(payload)
      }
    );

    const responseText = await upstream.text();

    let providerResponse;

    try {
      providerResponse = JSON.parse(responseText);
    } catch {
      providerResponse = {
        raw_response: responseText.slice(0, 2000)
      };
    }

    return json({
      ok: upstream.ok,
      provider_http_status: upstream.status,
      reference,
      provider_response: providerResponse
    }, upstream.ok ? 200 : 502);

  } catch (error) {
    console.error("OBPAY collection error:", error.message);

    return json({
      error: "Could not reach the payment provider"
    }, 502);
  }
}

// GITHUB REPOSITORY DISPATCH
async function sendRepositoryDispatch(event, env) {
  if (!env.GITHUB_TOKEN) {
    throw new Error("GITHUB_TOKEN is not configured");
  }

  const owner = env.GITHUB_OWNER || "extras-ug";
  const repo = env.GITHUB_REPO || "model";

  const apiUrl =
    `https://api.github.com/repos/${encodeURIComponent(owner)}/${encodeURIComponent(repo)}/dispatches`;

  const response = await fetch(apiUrl, {
    method: "POST",
    headers: {
      "authorization": `Bearer ${env.GITHUB_TOKEN}`,
      "accept": "application/vnd.github+json",
      "content-type": "application/json",
      "x-github-api-version": "2022-11-28",
      "user-agent": "Elijah-OBPay-Cloudflare-Worker"
    },
    body: JSON.stringify({
      event_type: env.GITHUB_EVENT_TYPE || "obpay_payment",
      client_payload: {
        verification_status: "unverified",
        received_at: new Date().toISOString(),
        payment_event: event
      }
    })
  });

  if (response.status !== 204) {
    const detail = (await response.text()).slice(0, 1000);

    throw new Error(
      `GitHub dispatch failed (${response.status}): ${detail}`
    );
  }

  return true;
}

// DETECT OBPAY TEST EVENTS
function isTestPing(event, request) {
  const headerEvent =
    request.headers.get("x-obpay-event") || "";

  const eventName =
    typeof event === "string"
      ? event
      : event?.type ||
        event?.event ||
        event?.event_type ||
        event?.name ||
        event?.action ||
        "";

  return (
    headerEvent.toLowerCase() === "test.ping" ||
    String(eventName).toLowerCase() === "test.ping"
  );
}

// RECEIVE OBPAY WEBHOOK
async function receiveWebhook(request, env) {
  let event;

  try {
    event = await readJson(request);
  } catch (error) {
    return json({
      error: error.message
    }, 400);
  }

  // Test events must not depend on GitHub.
  if (isTestPing(event, request)) {
    console.log("OBPAY test.ping received");

    return json({
      success: true,
      received: true,
      service: "Elijah OBPay Worker",
      message: "Webhook test successful"
    }, 200);
  }

  // Forward payment notifications.
  try {
    await sendRepositoryDispatch(event, env);

    const reference =
      typeof event?.reference === "string"
        ? event.reference.slice(0, 100)
        : null;

    return json({
      success: true,
      received: true,
      forwarded: true,
      reference,
      verification_status: "unverified",
      message:
        "Callback forwarded. Verify payment with OBPay before fulfilling any order."
    }, 200);

  } catch (error) {
    console.error(
      "Webhook forwarding failed:",
      error.message
    );

    return json({
      success: false,
      received: true,
      forwarded: false,
      error: "GitHub forwarding failed"
    }, 502);
  }
}

// MAIN WORKER
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const cors = corsHeaders(request, env);

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: cors
      });
    }

    if (
      url.pathname === "/health" &&
      request.method === "GET"
    ) {
      return json({
        ok: true,
        service: "Elijah OBPay Worker",
        status: "operational"
      }, 200, cors);
    }

    if (
      url.pathname === "/api/collect" &&
      request.method === "POST"
    ) {
      const response = await collectPayment(request, env);

      const headers = new Headers(response.headers);

      for (const [key, value] of Object.entries(cors)) {
        headers.set(key, value);
      }

      return new Response(response.body, {
        status: response.status,
        headers
      });
    }

    if (
      url.pathname === "/webhook" &&
      request.method === "POST"
    ) {
      const response = await receiveWebhook(request, env);

      const headers = new Headers(response.headers);

      for (const [key, value] of Object.entries(cors)) {
        headers.set(key, value);
      }

      return new Response(response.body, {
        status: response.status,
        headers
      });
    }

    return json({
      error: "Not found"
    }, 404, cors);
  }
};
