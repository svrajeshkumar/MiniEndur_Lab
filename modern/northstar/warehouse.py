"""Star schema for Power BI and SQL practice (SQLite locally; same DDL shape works on Postgres/SQL Server).

Grain
- fact_position: business_date x deal version x delivery month
- fact_pnl:      business_date x deal (MTM and day-over-day change)
"""
from __future__ import annotations

import csv
import datetime as dt
import sqlite3
from pathlib import Path

from . import data

ROOT = Path(__file__).resolve().parents[1]
DB_PATH = ROOT / "warehouse.db"
EXPORT_DIR = ROOT / "warehouse_export"
DDL = (ROOT / "sql" / "star_schema.sql").read_text(encoding="utf-8")


def business_days(end: dt.date, n: int) -> list[dt.date]:
    days, d = [], end
    while len(days) < n:
        if d.weekday() < 5:
            days.append(d)
        d -= dt.timedelta(days=1)
    return sorted(days)


def build(n_days: int = 10, as_of: dt.date = dt.date(2026, 11, 27)) -> Path:
    if DB_PATH.exists():
        DB_PATH.unlink()
    con = sqlite3.connect(DB_PATH)
    con.executescript(DDL)
    pfs = data.portfolios()
    con.executemany("INSERT INTO dim_portfolio VALUES (?,?,?,?,?)",
                    [(p["portfolio_id"], p["name"], p["business_unit"], p["commodity"], p["desk"]) for p in pfs])
    con.executemany("INSERT INTO dim_counterparty VALUES (?,?,?,?,?)",
                    [(p["party_id"], p["short_name"], p["long_name"], p["party_class"], p["int_ext"]) for p in data.parties()])
    versions = data.all_versions()
    con.executemany("INSERT INTO dim_deal VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    [(v["tran_num"], v["deal_tracking_num"], v["version_number"], v["current_flag"], v["tran_status"],
                      v["toolset"], v["ins_type"], v["buy_sell"], v["external_bunit"], v["internal_portfolio"],
                      v["trader"], v["location"], v["unit"], v["currency"]) for v in versions])
    dates = business_days(as_of, n_days)
    con.executemany("INSERT INTO dim_date VALUES (?,?,?,?,?)",
                    [(d.isoformat(), d.year, d.month, d.strftime("%Y-%m"), d.strftime("%a")) for d in dates])
    live = [v for v in versions if v["current_flag"] == 1 and v["tran_status"] not in ("Cancelled", "Matured")]
    pos_rows, pnl_rows = [], []
    for d in dates:
        for v in live:
            if v["trade_date"] > d.isoformat():
                continue                     # not traded yet on that business date
            mwh = data.to_mwh(data.signed_volume(v), v["unit"])
            for m, w in data.month_buckets(v["start_date"], v["end_date"]):
                pos_rows.append((d.isoformat(), v["tran_num"], v["deal_tracking_num"], v["internal_portfolio"], m,
                                 round(data.signed_volume(v) * w, 3), round(mwh * w, 3), v["unit"]))
            pnl_rows.append((d.isoformat(), v["deal_tracking_num"], v["tran_num"], v["internal_portfolio"],
                             v["currency"], data.deal_mtm(v, d)))
    con.executemany("INSERT INTO fact_position VALUES (?,?,?,?,?,?,?,?)", pos_rows)
    con.executemany("INSERT INTO fact_pnl (business_date, deal_tracking_num, tran_num, portfolio, currency, mtm) VALUES (?,?,?,?,?,?)", pnl_rows)
    con.commit()
    export(con)
    con.close()
    return DB_PATH


def export(con) -> None:
    """CSV per table, for Power BI Desktop: Get Data > Folder (or Text/CSV)."""
    EXPORT_DIR.mkdir(exist_ok=True)
    for (t,) in con.execute("SELECT name FROM sqlite_master WHERE type IN ('table','view') ORDER BY name"):
        cur = con.execute(f"SELECT * FROM {t}")
        with open(EXPORT_DIR / f"{t}.csv", "w", newline="", encoding="utf-8") as f:
            w = csv.writer(f)
            w.writerow([c[0] for c in cur.description])
            w.writerows(cur.fetchall())


def query(sql: str, params=()) -> list[tuple]:
    con = sqlite3.connect(DB_PATH)
    try:
        return con.execute(sql, params).fetchall()
    finally:
        con.close()
