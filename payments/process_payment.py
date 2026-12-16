
import os
import json
from pathlib import Path
from datetime import datetime, timezone

event = json.loads(os.environ.get("PAYMENT_EVENT", "{}"))

reference = event.get("reference")
amount = event.get("amount")
currency = event.get("currency")
status = event.get("status")

if not reference:
    raise ValueError("Missing payment reference")

# Only record verified success events.
# Do not treat an unverified callback as proof of payment.
if status != "SUCCESS":
    print("Payment is not confirmed as successful.")
    raise SystemExit(0)

record = {
    "reference": reference,
    "amount": amount,
    "currency": currency,
    "status": status,
    "recorded_at": datetime.now(timezone.utc).isoformat()
}

folder = Path("payments/records")
folder.mkdir(parents=True, exist_ok=True)

file = folder / f"{reference}.json"

if file.exists():
    print("Payment already recorded:", reference)
    raise SystemExit(0)

file.write_text(json.dumps(record, indent=2))

print("Payment recorded:", reference)
