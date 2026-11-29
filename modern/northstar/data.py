"""Read the MiniEndur CSV 'database' (shared with the Java lab) and derive positions.

The Java lab writes data/*.csv; this module reads the same files, so a deal booked
in MiniEndur shows up in the modern stack.
"""
from __future__ import annotations

import calendar
import csv
import datetime as dt
import os
from collections import defaultdict
from pathlib import Path

DATA_DIR = Path(os.environ.get("NS_DATA", Path(__file__).resolve().parents[2] / "data"))

THERM_TO_MWH = 0.0293071          # 1 therm = 0.0293071 MWh
PENCE_UNITS = {"therm"}           # NBP is quoted in GBp/therm in the lab data

# Synthetic forward curve: location -> (base price, monthly slope, winter premium)
CURVE_SPEC = {
    "DE-LU Base": (90.0, -0.6, 8.0),
    "GB Baseload": (70.0, -0.4, 6.0),
    "GB Peak": (78.0, -0.4, 7.0),
    "TTF": (36.0, -0.3, 4.0),
    "NBP": (98.0, -0.5, 9.0),
}


def _read(name: str) -> list[dict]:
    path = DATA_DIR / f"{name}.csv"
    with open(path, newline="", encoding="utf-8") as f:
        rows = list(csv.reader(f))
    header = [h.split(":")[0] for h in rows[0]]
    types = [h.split(":")[1] if ":" in h else "string" for h in rows[0]]
    out = []
    for r in rows[1:]:
        if not any(r):
            continue
        rec = {}
        for h, t, v in zip(header, types, r):
            if v == "":
                rec[h] = None
            elif t == "int":
                rec[h] = int(v)
            elif t == "double":
                rec[h] = float(v)
            else:
                rec[h] = v
        out.append(rec)
    return out


def all_versions() -> list[dict]:
    return _read("ab_tran")


def current_deals(include_cancelled: bool = False) -> list[dict]:
    rows = [r for r in all_versions() if r["current_flag"] == 1]
    if not include_cancelled:
        rows = [r for r in rows if r["tran_status"] not in ("Cancelled", "Matured")]
    return rows


def parties() -> list[dict]:
    return _read("party")


def portfolios() -> list[dict]:
    return _read("portfolio")


def tran_info() -> list[dict]:
    return _read("ab_tran_info")


def signed_volume(deal: dict) -> float:
    v = float(deal["position"] or 0)
    return v if deal["buy_sell"] == "Buy" else -v


def to_mwh(volume: float, unit: str) -> float:
    return volume * THERM_TO_MWH if unit == "therm" else volume


def month_buckets(start: str, end: str) -> list[tuple[str, float]]:
    """Split a delivery period into calendar months, weighted by days."""
    s, e = dt.date.fromisoformat(start), dt.date.fromisoformat(end)
    total = (e - s).days + 1
    out, cur = [], s
    while cur <= e:
        last = dt.date(cur.year, cur.month, calendar.monthrange(cur.year, cur.month)[1])
        seg_end = min(last, e)
        days = (seg_end - cur).days + 1
        out.append((cur.strftime("%Y-%m"), days / total))
        cur = seg_end + dt.timedelta(days=1)
    return out


def positions_by_month(deals: list[dict] | None = None) -> dict[tuple[str, str], float]:
    """(portfolio, YYYY-MM) -> signed MWh. Units converted so gas and power can be compared."""
    pos: dict[tuple[str, str], float] = defaultdict(float)
    for d in deals if deals is not None else current_deals():
        mwh = to_mwh(signed_volume(d), d["unit"])
        for month, w in month_buckets(d["start_date"], d["end_date"]):
            pos[(d["internal_portfolio"], month)] += mwh * w
    return dict(pos)


def forward_price(location: str, month: str, as_of: dt.date | None = None) -> float:
    """Deterministic synthetic forward curve (same numbers every run, good for teaching)."""
    base, slope, winter = CURVE_SPEC.get(location, (50.0, 0.0, 0.0))
    y, m = map(int, month.split("-"))
    as_of = as_of or dt.date(2026, 11, 27)
    months_out = (y - as_of.year) * 12 + (m - as_of.month)
    premium = winter if m in (11, 12, 1, 2) else 0.0
    return round(base + slope * months_out + premium + market_move(location, as_of), 2)


def market_move(location: str, as_of: dt.date) -> float:
    """Deterministic daily 'market move' so P&L changes day to day (seeded by date + location)."""
    import zlib
    h = zlib.crc32(f"{location}|{as_of.isoformat()}".encode())
    return round(((h % 1000) / 1000.0 - 0.5) * 4.0, 2)      # roughly -2 .. +2


def deal_mtm(deal: dict, as_of: dt.date | None = None) -> float:
    """MTM = (forward - deal price) x signed volume, summed over months. Pence converted to pounds."""
    total = 0.0
    for month, w in month_buckets(deal["start_date"], deal["end_date"]):
        fwd = forward_price(deal["location"], month, as_of)
        diff = fwd - float(deal["price"])
        if deal["unit"] in PENCE_UNITS:
            diff /= 100.0
        total += diff * signed_volume(deal) * w
    return round(total, 2)
