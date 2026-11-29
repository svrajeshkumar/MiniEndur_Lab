-- 12 practice queries on the NorthStar star schema (Lesson 30-31). Run in SQLite (warehouse.db) or Postgres.

-- 1. Latest business date in the warehouse
SELECT MAX(business_date) AS latest FROM dim_date;

-- 2. Current net position (MWh) by portfolio on the latest date
SELECT portfolio, ROUND(SUM(volume_mwh), 0) AS net_mwh
FROM fact_position WHERE business_date = (SELECT MAX(business_date) FROM dim_date)
GROUP BY portfolio ORDER BY portfolio;

-- 3. Portfolios with absolute net position above 50,000 MWh (HAVING, not WHERE)
SELECT portfolio, SUM(volume_mwh) AS net_mwh
FROM fact_position WHERE business_date = (SELECT MAX(business_date) FROM dim_date)
GROUP BY portfolio HAVING ABS(SUM(volume_mwh)) > 50000;

-- 4. Total MTM by portfolio and currency on the latest date (never add EUR and GBP!)
SELECT portfolio, currency, ROUND(SUM(mtm), 0) AS mtm
FROM fact_pnl WHERE business_date = (SELECT MAX(business_date) FROM dim_date)
GROUP BY portfolio, currency;

-- 5. Day-over-day P&L by portfolio (uses the window-function view)
SELECT business_date, portfolio, currency, ROUND(SUM(pnl_change), 0) AS pnl_change
FROM vw_pnl_change WHERE pnl_change IS NOT NULL
GROUP BY business_date, portfolio, currency ORDER BY business_date, portfolio;

-- 6. Top 3 deals by absolute P&L change per portfolio on the latest date
SELECT * FROM (
  SELECT business_date, portfolio, deal_tracking_num, ROUND(pnl_change, 0) AS pnl_change,
         ROW_NUMBER() OVER (PARTITION BY portfolio ORDER BY ABS(pnl_change) DESC) AS rn
  FROM vw_pnl_change WHERE business_date = (SELECT MAX(business_date) FROM dim_date)
) t WHERE rn <= 3;

-- 7. Running (cumulative) position across delivery months for one portfolio
SELECT delivery_month, net_mwh,
       SUM(net_mwh) OVER (ORDER BY delivery_month ROWS UNBOUNDED PRECEDING) AS cumulative_mwh
FROM vw_position_by_month
WHERE business_date = (SELECT MAX(business_date) FROM dim_date) AND portfolio = 'NS_GAS_TTF_TRADING';

-- 8. Deals with more than one version (amended deals) - why audit cares
SELECT deal_tracking_num, COUNT(*) AS versions FROM dim_deal GROUP BY deal_tracking_num HAVING COUNT(*) > 1;

-- 9. Exposure by counterparty (current versions only)
SELECT d.counterparty, ROUND(SUM(f.volume_mwh), 0) AS net_mwh
FROM fact_position f JOIN dim_deal d ON d.tran_num = f.tran_num
WHERE f.business_date = (SELECT MAX(business_date) FROM dim_date)
GROUP BY d.counterparty ORDER BY ABS(SUM(f.volume_mwh)) DESC;

-- 10. Data quality: positions on deals that are not current (should return 0 rows)
SELECT f.* FROM fact_position f JOIN dim_deal d ON d.tran_num = f.tran_num WHERE d.current_flag <> 1;

-- 11. Business dates missing a P&L snapshot (gap check against the calendar)
SELECT dd.business_date FROM dim_date dd LEFT JOIN (SELECT DISTINCT business_date FROM fact_pnl) p
  ON p.business_date = dd.business_date WHERE p.business_date IS NULL;

-- 12. Desk-level P&L change joined to the portfolio dimension
SELECT dp.desk, v.currency, ROUND(SUM(v.pnl_change), 0) AS pnl_change
FROM vw_pnl_change v JOIN dim_portfolio dp ON dp.portfolio = v.portfolio
WHERE v.business_date = (SELECT MAX(business_date) FROM dim_date)
GROUP BY dp.desk, v.currency;
