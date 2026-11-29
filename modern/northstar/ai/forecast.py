"""Day-ahead power price forecasting with honest backtesting (Lesson 45).

Synthetic hourly DE prices with daily/weekly shape, wind effect and noise. Features use only
information available at forecast time (lags >= 24h, forecast wind). Walk-forward backtest
against a naive 'same hour last week' baseline. Quantile models give P10/P90 bands.
"""
from __future__ import annotations

import math
import random


def synthetic_prices(days: int = 140, seed: int = 11):
    rnd = random.Random(seed)
    rows = []
    wind = 0.5
    for d in range(days):
        wind = min(1, max(0, wind + rnd.gauss(0, 0.15)))              # persistent daily wind level
        for h in range(24):
            weekday = d % 7
            shape = 18 * math.exp(-((h - 9) ** 2) / 8) + 22 * math.exp(-((h - 19) ** 2) / 6)
            weekend = -12 if weekday >= 5 else 0
            price = 70 + shape + weekend - 45 * wind + 0.05 * d + rnd.gauss(0, 6)
            rows.append({"t": d * 24 + h, "day": d, "hour": h, "weekday": weekday,
                         "wind_fcst": wind + rnd.gauss(0, 0.05), "price": price})
    return rows


def features(rows, i):
    r = rows[i]
    return [r["hour"], r["weekday"], r["wind_fcst"], rows[i - 24]["price"], rows[i - 168]["price"],
            1.0 if r["weekday"] >= 5 else 0.0]


def backtest(test_days: int = 14):
    rows = synthetic_prices()
    try:
        from sklearn.ensemble import GradientBoostingRegressor
    except ImportError:  # pragma: no cover
        GradientBoostingRegressor = None
    first_test = len(rows) // 24 - test_days
    errs_model, errs_naive, covered, n = [], [], 0, 0
    for day in range(first_test, first_test + test_days):            # walk forward one day at a time
        train_idx = [i for i in range(168, day * 24)]
        test_idx = list(range(day * 24, day * 24 + 24))
        X = [features(rows, i) for i in train_idx]; y = [rows[i]["price"] for i in train_idx]
        Xt = [features(rows, i) for i in test_idx]
        if GradientBoostingRegressor:
            mid = GradientBoostingRegressor(n_estimators=120, max_depth=3, random_state=0).fit(X, y).predict(Xt)
            lo = GradientBoostingRegressor(loss="quantile", alpha=0.1, n_estimators=120, max_depth=3, random_state=0).fit(X, y).predict(Xt)
            hi = GradientBoostingRegressor(loss="quantile", alpha=0.9, n_estimators=120, max_depth=3, random_state=0).fit(X, y).predict(Xt)
        else:
            mid = lo = hi = [x[3] for x in Xt]
        for j, i in enumerate(test_idx):
            actual = rows[i]["price"]
            errs_model.append(abs(mid[j] - actual))
            errs_naive.append(abs(rows[i - 168]["price"] - actual))
            covered += lo[j] <= actual <= hi[j]; n += 1
    mae_m = sum(errs_model) / len(errs_model); mae_n = sum(errs_naive) / len(errs_naive)
    return {"test_days": test_days, "mae_model": round(mae_m, 2), "mae_naive_last_week": round(mae_n, 2),
            "improvement_vs_naive": f"{(1 - mae_m / mae_n):.0%}", "p10_p90_coverage": f"{covered / n:.0%} (target ~80%)"}
