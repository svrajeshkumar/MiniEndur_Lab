"""Read-only ETRM tools shared by the MCP server and the agent (Lessons 51-52).

Rules for every tool: read-only, parameterised (no free-form SQL), small outputs, audited.
"""
from __future__ import annotations

import datetime as dt
import json
import re
from pathlib import Path

from .. import data
from . import rag

AUDIT = Path(__file__).resolve().parents[2] / "mcp_audit.log"
INCIDENTS = Path(__file__).resolve().parents[2] / "incidents"
LIMITS = {"DE-LU Base": 2000, "GB Baseload": 10000, "GB Peak": 10000, "TTF": 200000, "NBP": 400000}


def audit(tool: str, args: dict, user: str = "lab_user") -> None:
    with open(AUDIT, "a", encoding="utf-8") as f:
        f.write(json.dumps({"ts": dt.datetime.now().isoformat(timespec="seconds"), "user": user, "tool": tool, "args": args}) + "\n")


def list_portfolios() -> list[dict]:
    """List NorthStar portfolios with desk and commodity."""
    audit("list_portfolios", {})
    return [{"portfolio": p["name"], "desk": p["desk"], "commodity": p["commodity"]} for p in data.portfolios()]


def get_positions(portfolio: str | None = None) -> dict:
    """Net position in MWh by delivery month for live current deals (indicative)."""
    audit("get_positions", {"portfolio": portfolio})
    out: dict = {}
    for (pf, month), mwh in sorted(data.positions_by_month().items()):
        if portfolio and pf != portfolio:
            continue
        out.setdefault(pf, {})[month] = round(mwh, 1)
    return {"unit": "MWh", "label": "indicative, from the system of record", "positions": out}


def get_deal_history(deal_num: int) -> list[dict]:
    """Every version (tran_num) of a deal with status and key terms."""
    audit("get_deal_history", {"deal_num": deal_num})
    keep = ("deal_tracking_num", "tran_num", "version_number", "current_flag", "tran_status", "buy_sell",
            "position", "unit", "price", "currency", "location", "internal_portfolio")
    return [{k: r[k] for k in keep} for r in sorted(data.all_versions(), key=lambda r: r["tran_num"])
            if r["deal_tracking_num"] == int(deal_num)]


def get_pnl_summary() -> dict:
    """MTM by portfolio and currency for live current deals (lab synthetic curve)."""
    audit("get_pnl_summary", {})
    out: dict = {}
    for d in data.current_deals():
        k = f'{d["internal_portfolio"]} ({d["currency"]})'
        out[k] = round(out.get(k, 0) + data.deal_mtm(d), 0)
    return {"metric": "MTM", "by_portfolio": out}


def search_knowledge(query: str, role: str = "ops") -> list[dict]:
    """Search runbooks, policies and contract terms the role is allowed to see. Returns cited chunks."""
    audit("search_knowledge", {"query": query, "role": role})
    return [{"score": s, "citation": c.citation, "text": c.text} for s, c in rag.search(query, k=3, role=role)]


def check_trade(location: str, volume: float, price: float, month: str) -> dict:
    """Pre-trade check against the limits policy and the 20% price sanity rule. Does NOT book anything."""
    audit("check_trade", {"location": location, "volume": volume, "price": price, "month": month})
    fwd = data.forward_price(location, month)
    issues = []
    if location in LIMITS and volume > LIMITS[location]:
        issues.append(f"volume {volume:,.0f} exceeds per-deal limit {LIMITS[location]:,}")
    if abs(price - fwd) / fwd > 0.20:
        issues.append(f"price {price} is more than 20% from forward {fwd}")
    return {"ok": not issues, "forward_price": fwd, "issues": issues}


def read_incident_log(name: str) -> dict:
    """Read an incident log from the incidents folder and extract WARN/ERROR lines."""
    audit("read_incident_log", {"name": name})
    path = (INCIDENTS / Path(name).name)                       # no path traversal
    lines = path.read_text(encoding="utf-8").splitlines()
    return {"file": path.name, "problems": [l for l in lines if re.search(r"\b(WARN|ERROR)\b", l)]}
