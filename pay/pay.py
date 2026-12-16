import os, requests

r = requests.post(
    "https://obpay.online/api/public/v1/collect",
    headers={"Authorization": f"Bearer {os.environ['OBPAY_SECRET_KEY']}"},
    json={
        "amount": 5000,
        "currency": "UGX",
        "phone_number": "256732884216",
        "customer_name": "Elijah nabimanya ",
        "customer_email": "elijahnabimanya80@gmail.com",
        "reference": "ORDER-1001",
        "callback_url": "https://yoursite.com/obpay/callback",
    },
    timeout=30,
)
print(r.json())
