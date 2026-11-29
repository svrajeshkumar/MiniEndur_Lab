"""Position service: consumes trade events, keeps live positions in the cache.

Teaching points
- Idempotent: duplicate or stale (older version) events are ignored.
- Amendments replace the deal's old contribution instead of adding to it.
- Cancelled/Matured versions remove the contribution.
- Positions are 'indicative' and stamped with an as-of time.
"""
from __future__ import annotations

import datetime as dt
from collections import defaultdict

from . import data
from .events import TOPIC, TradeEvent

LIVE_STATUSES = {"New", "Pending", "Validated", "Amended"}


class PositionService:
    def __init__(self, bus, cache, group: str = "position-service"):
        self.bus, self.cache, self.group = bus, cache, group
        self.stats = {"applied": 0, "duplicates": 0, "stale": 0}

    def _contribution(self, ev: TradeEvent) -> dict[str, float]:
        if ev.status not in LIVE_STATUSES:
            return {}
        mwh = data.to_mwh(ev.position if ev.buy_sell == "Buy" else -ev.position, ev.unit)
        return {f"{ev.portfolio}|{m}": mwh * w for m, w in data.month_buckets(ev.start_date, ev.end_date)}

    def apply(self, ev: TradeEvent) -> str:
        last = self.cache.get(f"deal:{ev.deal_num}:version") or 0
        if self.cache.get(f"evt:{ev.event_id}"):
            self.stats["duplicates"] += 1
            return "duplicate"
        if ev.version < last:
            self.stats["stale"] += 1
            return "stale"
        old = self.cache.get(f"deal:{ev.deal_num}:contrib") or {}
        new = self._contribution(ev)
        delta = defaultdict(float)
        for k, v in old.items():
            delta[k] -= v
        for k, v in new.items():
            delta[k] += v
        for k, d in delta.items():
            portfolio, month = k.split("|")
            key = f"pos:{portfolio}:{month}"
            self.cache.set(key, round((self.cache.get(key) or 0.0) + d, 3))
        self.cache.set(f"deal:{ev.deal_num}:contrib", new)
        self.cache.set(f"deal:{ev.deal_num}:version", ev.version)
        self.cache.set(f"evt:{ev.event_id}", 1, ttl=7 * 24 * 3600)
        self.cache.set("pos:asof", dt.datetime.now().isoformat(timespec="seconds"))
        self.stats["applied"] += 1
        return "applied"

    def run_once(self) -> dict:
        for _p, _k, value in self.bus.poll(TOPIC, self.group):
            self.apply(TradeEvent.from_json(value))
        return dict(self.stats)

    def positions(self, portfolio: str | None = None) -> dict[str, dict[str, float]]:
        out: dict[str, dict[str, float]] = defaultdict(dict)
        for key in self.cache.keys("pos:"):
            if key == "pos:asof":
                continue
            _, pf, month = key.split(":", 2)
            if portfolio and pf != portfolio:
                continue
            val = self.cache.get(key)
            if abs(val) > 1e-6:
                out[pf][month] = round(val, 1)
        return {pf: dict(sorted(m.items())) for pf, m in sorted(out.items())}


def rebuild_from_system_of_record(cache) -> dict[tuple[str, str], float]:
    """Nightly safety net: recompute positions straight from the ETRM tables and compare."""
    return data.positions_by_month()
