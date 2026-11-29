"""Trade events and the outbox pattern.

Every ab_tran version becomes one TradeEvent. The key is the deal number so that
all versions of a deal land on the same Kafka partition and stay in order.
"""
from __future__ import annotations

import json
import uuid
from dataclasses import asdict, dataclass

from . import data

TOPIC = "etrm.trades.v1"

# JSON Schema for the event contract (register it in a schema registry in real life)
TRADE_EVENT_SCHEMA = {
    "$schema": "https://json-schema.org/draft/2020-12/schema",
    "title": "TradeEvent", "type": "object",
    "required": ["event_id", "event_type", "deal_num", "tran_num", "version", "status", "portfolio",
                 "buy_sell", "position", "unit", "price", "currency", "location", "start_date", "end_date"],
    "properties": {
        "event_id": {"type": "string"}, "event_type": {"enum": ["TradeBooked", "TradeAmended", "TradeStatusChanged"]},
        "deal_num": {"type": "integer"}, "tran_num": {"type": "integer"}, "version": {"type": "integer"},
        "status": {"type": "string"}, "portfolio": {"type": "string"}, "buy_sell": {"enum": ["Buy", "Sell"]},
        "position": {"type": "number"}, "unit": {"type": "string"}, "price": {"type": "number"},
        "currency": {"type": "string"}, "location": {"type": "string"},
        "start_date": {"type": "string"}, "end_date": {"type": "string"},
    },
}


@dataclass(frozen=True)
class TradeEvent:
    event_id: str
    event_type: str
    deal_num: int
    tran_num: int
    version: int
    status: str
    portfolio: str
    buy_sell: str
    position: float
    unit: str
    price: float
    currency: str
    location: str
    start_date: str
    end_date: str

    @property
    def key(self) -> str:
        return str(self.deal_num)

    def to_json(self) -> str:
        return json.dumps(asdict(self))

    @staticmethod
    def from_json(s: str) -> "TradeEvent":
        return TradeEvent(**json.loads(s))


def from_tran(row: dict) -> TradeEvent:
    etype = "TradeBooked" if row["version_number"] == 1 else "TradeAmended"
    return TradeEvent(
        # deterministic id = idempotency key (same tran -> same id even if re-sent)
        event_id=str(uuid.uuid5(uuid.NAMESPACE_URL, f"northstar/{row['tran_num']}/{row['tran_status']}")),
        event_type=etype, deal_num=row["deal_tracking_num"], tran_num=row["tran_num"],
        version=row["version_number"], status=row["tran_status"], portfolio=row["internal_portfolio"],
        buy_sell=row["buy_sell"], position=float(row["position"]), unit=row["unit"], price=float(row["price"]),
        currency=row["currency"], location=row["location"], start_date=row["start_date"], end_date=row["end_date"],
    )


def outbox_events() -> list[TradeEvent]:
    """What an outbox relay would publish: every version, in tran_num order."""
    return [from_tran(r) for r in sorted(data.all_versions(), key=lambda r: r["tran_num"])]
