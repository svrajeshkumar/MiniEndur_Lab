-- NorthStar trading analytics star schema (SQLite / Postgres / SQL Server friendly)
-- Grain: fact_position = business_date x deal version (tran_num) x delivery month
--        fact_pnl      = business_date x deal

CREATE TABLE dim_portfolio   (portfolio_id INTEGER PRIMARY KEY, portfolio VARCHAR(60), business_unit VARCHAR(60), commodity VARCHAR(30), desk VARCHAR(60));
CREATE TABLE dim_counterparty(party_id INTEGER PRIMARY KEY, short_name VARCHAR(60), long_name VARCHAR(120), party_class VARCHAR(30), int_ext VARCHAR(10));
CREATE TABLE dim_deal        (tran_num INTEGER PRIMARY KEY, deal_tracking_num INTEGER, version_number INTEGER, current_flag INTEGER,
                              tran_status VARCHAR(20), toolset VARCHAR(30), ins_type VARCHAR(30), buy_sell VARCHAR(4),
                              counterparty VARCHAR(60), portfolio VARCHAR(60), trader VARCHAR(40), location VARCHAR(40),
                              unit VARCHAR(10), currency VARCHAR(3));
CREATE TABLE dim_date        (business_date DATE PRIMARY KEY, year INTEGER, month INTEGER, year_month VARCHAR(7), weekday VARCHAR(3));
CREATE TABLE fact_position   (business_date DATE, tran_num INTEGER, deal_tracking_num INTEGER, portfolio VARCHAR(60),
                              delivery_month VARCHAR(7), volume_native NUMERIC(18,3), volume_mwh NUMERIC(18,3), unit VARCHAR(10));
CREATE TABLE fact_pnl        (business_date DATE, deal_tracking_num INTEGER, tran_num INTEGER, portfolio VARCHAR(60),
                              currency VARCHAR(3), mtm NUMERIC(18,2));

-- Day-over-day P&L per deal with a window function (business days, not calendar days)
CREATE VIEW vw_pnl_change AS
SELECT business_date, deal_tracking_num, portfolio, currency, mtm,
       mtm - LAG(mtm) OVER (PARTITION BY deal_tracking_num ORDER BY business_date) AS pnl_change
FROM fact_pnl;

-- Portfolio position by delivery month on each business date
CREATE VIEW vw_position_by_month AS
SELECT business_date, portfolio, delivery_month, SUM(volume_mwh) AS net_mwh
FROM fact_position
GROUP BY business_date, portfolio, delivery_month;
