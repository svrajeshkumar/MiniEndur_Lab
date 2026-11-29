"""REST API for positions and deals (Lesson 38). Run:  uvicorn northstar.api:app --reload
Then open http://localhost:8000/docs for the OpenAPI page.
"""
from __future__ import annotations

from fastapi import FastAPI, HTTPException

from . import data
from .bus import make_bus
from .cache import make_cache
from .events import TOPIC, outbox_events
from .position_service import PositionService

app = FastAPI(title="NorthStar Position API (MiniEndur lab)", version="1.0")
_bus, _cache = make_bus(), make_cache()
_svc = PositionService(_bus, _cache)


def _bootstrap() -> None:
    """Local mode: publish the outbox and consume it so the cache is warm."""
    if _cache.get("pos:asof") is None:
        for ev in outbox_events():
            _bus.publish(TOPIC, ev.key, ev.to_json())
        _svc.run_once()


@app.get("/health")
def health():
    _bootstrap()
    return {"status": "ok", "positions_asof": _cache.get("pos:asof"), "label": "indicative"}


@app.get("/positions")
def positions(portfolio: str | None = None):
    _bootstrap()
    return {"asof": _cache.get("pos:asof"), "label": "indicative", "unit": "MWh", "positions": _svc.positions(portfolio)}


@app.get("/deals/{deal_num}/history")
def deal_history(deal_num: int):
    rows = [r for r in data.all_versions() if r["deal_tracking_num"] == deal_num]
    if not rows:
        raise HTTPException(404, f"Deal {deal_num} not found")
    return sorted(rows, key=lambda r: r["tran_num"])


@app.get("/pnl")
def pnl():
    out = {}
    for d in data.current_deals():
        key = f'{d["internal_portfolio"]} ({d["currency"]})'
        out[key] = round(out.get(key, 0.0) + data.deal_mtm(d), 2)
    return {"metric": "MTM", "by_portfolio": out}
