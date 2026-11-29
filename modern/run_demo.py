"""Run every part of the modern lab in order (local mode: no Docker needed).

    python run_demo.py            # all steps
    python run_demo.py events     # one step: events | cache | warehouse | forecast | anomaly | capture | rag | mcp | agent
"""
import json
import sys

from northstar import data
from northstar.bus import InMemoryBus
from northstar.cache import DictCache
from northstar.events import TOPIC, outbox_events
from northstar.position_service import PositionService


def h(title):
    print("\n" + "=" * 72 + f"\n {title}\n" + "=" * 72)


def step_events():
    h("1. OUTBOX -> KAFKA-STYLE BUS (partitions keyed by deal number)")
    bus = InMemoryBus(partitions=3)
    for ev in outbox_events():
        p = bus.publish(TOPIC, ev.key, ev.to_json())
        print(f"  deal {ev.deal_num:<5} v{ev.version} {ev.status:<10} -> partition {p}")
    print(f"  consumer lag before processing: {bus.lag(TOPIC, 'position-service')}")
    return bus


def step_cache(bus=None):
    h("2. POSITION SERVICE -> CACHE (idempotent, version-aware)")
    bus = bus or step_events()
    cache = DictCache()
    svc = PositionService(bus, cache)
    print("  first pass :", svc.run_once())
    bus.reset_group(TOPIC, "position-service")             # replay everything = duplicates
    print("  replay     :", svc.run_once(), "<- duplicates ignored, positions unchanged")
    live = svc.positions()
    sor = data.positions_by_month()
    diff = max(abs(live.get(pf, {}).get(m, 0) - round(v, 1)) for (pf, m), v in sor.items())
    print(f"  reconciliation vs system of record: max difference = {diff:.1f} MWh")
    for pf, months in live.items():
        print(f"  {pf:<24}", ", ".join(f"{m}: {v:,.0f}" for m, v in list(months.items())[:4]))
    return cache


def step_warehouse():
    h("3. STAR SCHEMA FOR SQL + POWER BI")
    from northstar import warehouse
    path = warehouse.build()
    print(f"  built {path.name} and CSVs in warehouse_export/ (Power BI: Get Data > Folder)")
    for row in warehouse.query("SELECT portfolio, currency, ROUND(SUM(pnl_change),0) FROM vw_pnl_change "
                               "WHERE business_date=(SELECT MAX(business_date) FROM dim_date) GROUP BY 1,2"):
        print(f"  P&L change today  {row[0]:<24} {row[1]} {row[2]:>12,.0f}")


def step_forecast():
    h("4. ML FORECAST: day-ahead price, walk-forward backtest")
    from northstar.ai import forecast
    print(" ", json.dumps(forecast.backtest(), indent=2).replace("\n", "\n  "))


def step_anomaly():
    h("5. ANOMALY DETECTION: fat-finger bookings")
    from northstar.ai import anomaly
    for r in anomaly.scan(anomaly.FAT_FINGER_EXAMPLES):
        mark = "FLAG" if r["flag"] else "ok  "
        print(f"  {mark} deal {str(r['deal']):<10} {r['location']:<12} z_vol={r['z_volume']:>6} z_px={r['z_price']:>6} {'; '.join(r['reasons'])}")


def step_capture():
    h("6. GENAI TRADE CAPTURE: chat -> validated deal draft (human approves)")
    from northstar.ai import trade_capture
    for chat in trade_capture.SAMPLE_CHATS:
        r = trade_capture.capture(chat)
        d = r.get("deal_draft", {})
        print(f"\n  CHAT: {chat}\n  -> {r['status']}  {d.get('buy_sell')} {d.get('position')} {d.get('unit')} {d.get('location')} "
              f"{d.get('start_date')} @ {d.get('price')}  issues={r['issues']} warnings={r.get('warnings')}")


def step_rag():
    h("7. RAG: permission-aware search with citations")
    from northstar.ai import rag
    for q, role in [("TTF curve only has 14 points, what should I do?", "ops"),
                    ("What is the unsecured credit threshold with Atlas?", "ops"),
                    ("What is the unsecured credit threshold with Atlas?", "risk")]:
        a = rag.answer(q, role=role)
        print(f"\n  [{role}] Q: {q}\n  A: {a['answer']}\n  sources: {a['citations']}")
    print("\n  retrieval eval:", rag.evaluate())


def step_mcp():
    h("8. MCP SERVER: tools any AI assistant can call (read-only, audited)")
    from northstar.ai import tools
    import importlib
    srv = importlib.import_module("northstar.ai.mcp_server").server
    print("  server:", srv.name)
    print("  check_trade:", tools.check_trade("DE-LU Base", 5000, 92.0, "2027-03"))
    print("  deal 1009 history:", [(r["tran_num"], r["tran_status"]) for r in tools.get_deal_history(1009)])
    print("  start it for Claude Desktop with:  python -m northstar.ai.mcp_server")


def step_agent():
    h("9. AGENT: triage last night's failed EOD (recommend-only)")
    from northstar.ai import agent
    r = agent.triage()
    for s in r["steps"]:
        print("  step:", s)
    for hy in r["hypotheses"]:
        print("  hypothesis:", hy)
    for a in r["recommended_actions"]:
        print(f"  action ({'needs approval' if a['requires_approval'] else 'info'}): {a['action']}")


STEPS = {"events": step_events, "cache": step_cache, "warehouse": step_warehouse, "forecast": step_forecast,
         "anomaly": step_anomaly, "capture": step_capture, "rag": step_rag, "mcp": step_mcp, "agent": step_agent}

if __name__ == "__main__":
    chosen = sys.argv[1:] or list(STEPS)
    bus = None
    for name in chosen:
        if name == "events":
            bus = step_events()
        elif name == "cache":
            step_cache(bus)
        else:
            STEPS[name]()
