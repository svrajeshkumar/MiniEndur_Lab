"""GenAI trade capture: trader chat -> validated deal draft (Lesson 48).

Pipeline (the pattern that survives compliance review):
  1. EXTRACT   free text -> fields (LLM if ANTHROPIC_API_KEY is set, else a rule-based extractor)
  2. NORMALISE deterministic rules for dates, units, products (never let the LLM 'guess' a year)
  3. VALIDATE  reference data, limits, price sanity vs the forward curve
  4. HUMAN     always returns needs_human_confirmation=True; booking goes through the ETRM API
"""
from __future__ import annotations

import calendar
import datetime as dt
import json
import os
import re

from .. import data

MONTHS = {m.lower(): i for i, m in enumerate(calendar.month_abbr) if m}
CPTY_ALIASES = {"atlas": "ATLAS POWER - BU", "blue river": "BLUE RIVER GAS - BU", "helios": "HELIOS RENEWABLES - BU",
                "eex": "EEX - BU", "ice": "ICE ENDEX - BU"}
LOCATIONS = {"de base": "DE-LU Base", "de-lu": "DE-LU Base", "german base": "DE-LU Base", "gb base": "GB Baseload",
             "uk base": "GB Baseload", "gb peak": "GB Peak", "ttf": "TTF", "nbp": "NBP"}
LIMITS = {"DE-LU Base": (2000, "MWh"), "GB Baseload": (10000, "MWh"), "GB Peak": (10000, "MWh"),
          "TTF": (200000, "MWh"), "NBP": (400000, "therm")}
PORTFOLIO = {"DE-LU Base": "NS_PWR_DE_FLOW", "GB Baseload": "NS_PWR_UK_ORIGINATION", "GB Peak": "NS_PWR_UK_ORIGINATION",
             "TTF": "NS_GAS_TTF_TRADING", "NBP": "NS_GAS_NBP_STORAGE"}


def extract_rules(text: str) -> dict:
    t = text.lower()
    side = "Buy" if re.search(r"\b(buy|buys|bought|lift|lifted|paid)\b", t) else ("Sell" if re.search(r"\b(sell|sells|sold|hit|given)\b", t) else None)
    qty = re.search(r"(\d+(?:\.\d+)?)\s*(k)?\s*(mwh|mw|therms?)(\s*/\s*day|\s*a day|/d)?", t)
    month = re.search(r"\b(" + "|".join(MONTHS) + r")[a-z]*[-\s']?(\d{2,4})?\b", t)
    price = re.search(r"(?:@|at)\s*(\d+(?:\.\d+)?)\s*(p)?", t)
    loc = next((v for k, v in LOCATIONS.items() if k in t), None)
    cpty = next((v for k, v in CPTY_ALIASES.items() if re.search(rf"\b{k}\b", t)), None)
    return {
        "buy_sell": side,
        "quantity": float(qty.group(1)) * (1000 if qty and qty.group(2) else 1) if qty else None,
        "quantity_unit": (qty.group(3).rstrip("s") if qty else None),
        "per_day": bool(qty and qty.group(4)),
        "month": month.group(1)[:3] if month else None,
        "year": month.group(2) if month and month.group(2) else None,
        "price": float(price.group(1)) if price else None,
        "price_in_pence": bool(price and price.group(2)),
        "location": loc, "counterparty": cpty,
    }


def extract_llm(text: str) -> dict:  # pragma: no cover - needs an API key
    """Tool-calling with a strict schema; the model must leave unknown fields null (no guessing)."""
    import urllib.request
    schema = {"type": "object", "properties": {k: {"type": ["string", "number", "boolean", "null"]} for k in
              ["buy_sell", "quantity", "quantity_unit", "per_day", "month", "year", "price", "price_in_pence", "location", "counterparty"]}}
    body = {"model": os.environ.get("NS_LLM_MODEL", "claude-sonnet-5-5"), "max_tokens": 300,
            "tools": [{"name": "record_trade", "description": "Record fields stated in the chat. Use null if not stated. Do NOT infer years or units.",
                       "input_schema": schema}],
            "tool_choice": {"type": "tool", "name": "record_trade"},
            "messages": [{"role": "user", "content": f"Trader chat (NorthStar's perspective): {text}"}]}
    req = urllib.request.Request("https://api.anthropic.com/v1/messages", data=json.dumps(body).encode(),
                                 headers={"x-api-key": os.environ["ANTHROPIC_API_KEY"], "anthropic-version": "2023-06-01",
                                          "content-type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        blocks = json.loads(r.read())["content"]
    fields = next(b["input"] for b in blocks if b["type"] == "tool_use")
    # map free-text names through the same reference-data aliases as the rule path
    fields["location"] = next((v for k, v in LOCATIONS.items() if k in str(fields.get("location", "")).lower()), fields.get("location"))
    fields["counterparty"] = next((v for k, v in CPTY_ALIASES.items() if k in str(fields.get("counterparty", "")).lower()), fields.get("counterparty"))
    return fields


def hours_in_month(year: int, month: int) -> int:
    """Baseload hours in CET/CEST: spring DST month loses 1 hour, autumn DST month gains 1."""
    h = calendar.monthrange(year, month)[1] * 24
    return h - 1 if month == 3 else h + 1 if month == 10 else h


def capture(text: str, trade_date: dt.date = dt.date(2026, 11, 27)) -> dict:
    f = extract_llm(text) if os.environ.get("ANTHROPIC_API_KEY") else extract_rules(text)
    issues, warnings = [], []
    for k in ("buy_sell", "quantity", "month", "price", "location", "counterparty"):
        if not f.get(k):
            issues.append(f"missing {k}")
    if issues:
        return {"status": "REJECTED", "fields": f, "issues": issues, "needs_human_confirmation": True}

    m = MONTHS[f["month"].lower()[:3]]
    if f.get("year"):
        y = int(f["year"]); y = y + 2000 if y < 100 else y
    else:                                    # rule: next occurrence after trade date, but FLAG it
        y = trade_date.year if m > trade_date.month else trade_date.year + 1
        warnings.append(f"year not stated: assumed {y}, trader must confirm")
    start = dt.date(y, m, 1); end = dt.date(y, m, calendar.monthrange(y, m)[1])

    unit = "therm" if f["quantity_unit"] == "therm" else "MWh"
    qty = f["quantity"]
    if f["quantity_unit"] == "mw":           # MW of baseload -> MWh for the month
        qty = qty * hours_in_month(y, m)
    elif f.get("per_day"):
        qty = qty * calendar.monthrange(y, m)[1]

    price = f["price"]
    fwd = data.forward_price(f["location"], f"{y}-{m:02d}", trade_date)
    dev = abs(price - fwd) / fwd
    if dev > 0.20:
        issues.append(f"price {price} is {dev:.0%} away from forward {fwd} (limit 20%)")
    limit, lunit = LIMITS[f["location"]]
    if qty > limit:
        issues.append(f"volume {qty:,.0f} {unit} exceeds per-deal limit {limit:,} {lunit}")
    known = {p["short_name"] for p in data.parties()}
    if f["counterparty"] not in known:
        issues.append(f"unknown counterparty {f['counterparty']}")

    deal = {"toolset": "Commodity", "ins_type": ("GAS" if f["location"] in ("TTF", "NBP") else "PWR") + "-PHYS-FWD",
            "buy_sell": f["buy_sell"], "internal_bunit": "NS GAS TRADING - BU" if f["location"] in ("TTF", "NBP") else "NS POWER TRADING - BU",
            "external_bunit": f["counterparty"], "internal_portfolio": PORTFOLIO[f["location"]],
            "start_date": start.isoformat(), "end_date": end.isoformat(), "position": round(qty, 3), "unit": unit,
            "price": price, "currency": "GBP" if f["location"].startswith(("GB", "NBP")) else "EUR", "location": f["location"]}
    return {"status": "BLOCKED" if issues else "READY_FOR_APPROVAL", "deal_draft": deal, "issues": issues,
            "warnings": warnings, "source_text": text, "needs_human_confirmation": True,
            "extractor": "llm" if os.environ.get("ANTHROPIC_API_KEY") else "rules"}


SAMPLE_CHATS = [
    "NS buys 2 MW Jan-27 DE base from Atlas @ 93.10",
    "sold 10k therms/day Feb NBP to Blue River at 97.5p",
    "lifted 50 MW Mar-27 German base from Atlas @ 92",
    "bought 5000 MWh TTF Apr-27 from Helios at 9.25",
]
