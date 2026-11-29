"""Regression tests for the modern lab (Lesson 42). Run: python -m pytest -q   (or: python tests/test_lab.py)"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from northstar import data
from northstar.bus import InMemoryBus
from northstar.cache import DictCache
from northstar.events import TOPIC, outbox_events, TradeEvent
from northstar.position_service import PositionService


def _service():
    bus, cache = InMemoryBus(), DictCache()
    for ev in outbox_events():
        bus.publish(TOPIC, ev.key, ev.to_json())
    svc = PositionService(bus, cache)
    svc.run_once()
    return bus, cache, svc


def test_same_deal_same_partition():
    bus = InMemoryBus(3)
    assert len({bus.partition_for("1009") for _ in range(5)}) == 1


def test_positions_reconcile_with_system_of_record():
    _, _, svc = _service()
    live = svc.positions()
    for (pf, m), v in data.positions_by_month().items():
        assert abs(live.get(pf, {}).get(m, 0) - round(v, 1)) < 0.2


def test_replay_is_idempotent():
    bus, _, svc = _service()
    before = svc.positions()
    bus.reset_group(TOPIC, "position-service")
    svc.run_once()
    assert svc.positions() == before


def test_stale_version_ignored():
    _, cache, svc = _service()
    old = [e for e in outbox_events() if e.deal_num == 1009 and e.version == 1][0]
    fresh = TradeEvent(**{**old.__dict__, "event_id": "new-id-for-stale-test"})
    assert svc.apply(fresh) == "stale"


def test_trade_capture_blocks_over_limit_and_bad_price():
    from northstar.ai import trade_capture as tc
    assert tc.capture("lifted 50 MW Mar-27 German base from Atlas @ 92")["status"] == "BLOCKED"
    assert tc.capture("bought 5000 MWh TTF Apr-27 from Helios at 9.25")["status"] == "BLOCKED"
    ok = tc.capture("NS buys 2 MW Jan-27 DE base from Atlas @ 93.10")
    assert ok["status"] == "READY_FOR_APPROVAL" and ok["needs_human_confirmation"]
    assert ok["deal_draft"]["position"] == 2 * 744


def test_dst_hours():
    from northstar.ai.trade_capture import hours_in_month
    assert hours_in_month(2027, 3) == 743 and hours_in_month(2027, 10) == 745


def test_rag_permissions_and_recall():
    from northstar.ai import rag
    assert all(c.access == "all" for _, c in rag.search("credit threshold Atlas", role="ops"))
    assert any(c.access == "risk" for _, c in rag.search("credit threshold Atlas", role="risk"))
    assert rag.evaluate()["recall_at_k"] >= 0.8


def test_anomaly_flags_fat_fingers():
    from northstar.ai import anomaly
    res = {r["deal"]: r["flag"] for r in anomaly.scan(anomaly.FAT_FINGER_EXAMPLES)}
    assert res["test-qty"] and res["test-price"]


def test_agent_finds_curve_issue():
    from northstar.ai import agent
    r = agent.triage()
    assert any("TTF" in h for h in r["hypotheses"])
    assert all(a["requires_approval"] for a in r["recommended_actions"][:2])


if __name__ == "__main__":
    fns = [v for k, v in dict(globals()).items() if k.startswith("test_")]
    for fn in fns:
        fn(); print("PASS", fn.__name__)
    print(f"{len(fns)} tests passed")
