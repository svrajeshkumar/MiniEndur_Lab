"""Anomaly detection on new bookings (Lesson 46): rules + robust statistics.

Robust z-score = 0.6745 * (x - median) / MAD. It is not distorted by the outliers we hunt.
We score two features per deal against that product's history:
  - log volume (fat-finger quantity: an extra zero)
  - price deviation from the forward curve (fat-finger price: wrong decimal)
"""
from __future__ import annotations

import math
import random
import statistics as st

from .. import data


def robust_z(x: float, sample: list[float]) -> float:
    med = st.median(sample)
    mad = st.median([abs(v - med) for v in sample]) or 1e-9
    return 0.6745 * (x - med) / mad


def synthetic_history(n: int = 400, seed: int = 7) -> list[dict]:
    """Plausible past NorthStar bookings per location (volume and price deviation from curve)."""
    rnd = random.Random(seed)
    typical = {"DE-LU Base": 700, "GB Baseload": 6000, "GB Peak": 2000, "TTF": 80000, "NBP": 250000}
    hist = []
    for _ in range(n):
        loc = rnd.choice(list(typical))
        hist.append({"location": loc, "volume": typical[loc] * math.exp(rnd.gauss(0, 0.35)),
                     "price_dev": rnd.gauss(0, 0.08)})
    return hist


def score_deal(deal: dict, history: list[dict], threshold: float = 3.5) -> dict:
    same = [h for h in history if h["location"] == deal["location"]]
    month = deal["start_date"][:7]
    fwd = data.forward_price(deal["location"], month)
    price_dev = (float(deal["price"]) - fwd) / fwd
    z_vol = robust_z(math.log(float(deal["position"])), [math.log(h["volume"]) for h in same])
    z_px = robust_z(price_dev, [h["price_dev"] for h in same])
    reasons = []
    if abs(z_vol) > threshold:
        reasons.append(f"volume {float(deal['position']):,.0f} is unusual for {deal['location']} (robust z={z_vol:.1f})")
    if abs(z_px) > threshold:
        reasons.append(f"price {deal['price']} is {price_dev:+.0%} vs forward {fwd} (robust z={z_px:.1f})")
    return {"deal": deal.get("deal_tracking_num", "new"), "location": deal["location"], "z_volume": round(z_vol, 2),
            "z_price": round(z_px, 2), "flag": bool(reasons), "reasons": reasons}


def scan(extra: list[dict] | None = None) -> list[dict]:
    hist = synthetic_history()
    deals = data.current_deals() + (extra or [])
    return [score_deal(d, hist) for d in deals]


FAT_FINGER_EXAMPLES = [
    {"deal_tracking_num": "test-qty", "location": "DE-LU Base", "position": 7440, "price": 92.5, "start_date": "2027-01-01"},
    {"deal_tracking_num": "test-price", "location": "TTF", "position": 90000, "price": 3.84, "start_date": "2027-01-01"},
]
