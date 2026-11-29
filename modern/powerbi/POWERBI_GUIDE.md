# Power BI on the NorthStar star schema (Lessons 32-35)

## 1. Load the data (10 minutes)
1. Run `python run_demo.py warehouse`. It creates `warehouse_export/` with one CSV per table and view.
2. Power BI Desktop > **Get Data > Folder** > pick `warehouse_export` > **Transform Data**. Or load each CSV with **Text/CSV**.
3. In Power Query, set types: `business_date` = Date, `volume_mwh`/`mtm`/`pnl_change` = Decimal number.
4. Docker users: point Power BI at Postgres (`localhost:5432`, database `warehouse`, user `northstar`) instead.

## 2. Model (star schema)
- `dim_date[business_date]` 1-* `fact_position[business_date]`, `fact_pnl[business_date]`, `vw_pnl_change[business_date]`
- `dim_portfolio[portfolio]` 1-* the same three facts on `portfolio`
- `dim_deal[tran_num]` 1-* `fact_position[tran_num]`
- Single-direction filters, and mark `dim_date` as a date table.
- Add a column to `dim_date`: `PrevBusinessDate = CALCULATE(MAX(dim_date[business_date]), FILTER(ALL(dim_date), dim_date[business_date] < EARLIER(dim_date[business_date])))`

## 3. DAX measures (copy into a Measures table)
```DAX
Net MWh = SUM ( fact_position[volume_mwh] )

Total MTM = SUM ( fact_pnl[mtm] )

MTM Prev Business Day =
VAR prev = MAX ( dim_date[PrevBusinessDate] )
RETURN CALCULATE ( [Total MTM], dim_date[business_date] = prev )

P&L Change = [Total MTM] - [MTM Prev Business Day]

P&L Change (view) = SUM ( vw_pnl_change[pnl_change] )        -- should match P&L Change: reconcile!

Long MWh  = CALCULATE ( [Net MWh], fact_position[volume_mwh] > 0 )
Short MWh = CALCULATE ( [Net MWh], fact_position[volume_mwh] < 0 )

Deals Live = DISTINCTCOUNT ( fact_position[deal_tracking_num] )

Top Mover Deal =
TOPN ( 1, VALUES ( fact_pnl[deal_tracking_num] ), ABS ( [P&L Change] ), DESC )

Data As Of = "Data as of " & FORMAT ( MAX ( dim_date[business_date] ), "dd-mmm-yyyy" )
```
Never add EUR and GBP: put `currency` on every P&L visual, or add an FX table and a converted measure.

## 4. Pages to build
1. **Head of Trading**: cards (P&L Change, Total MTM, Deals Live, Data As Of), P&L change by desk, top movers table.
2. **Positions**: matrix of portfolio x `delivery_month` showing Net MWh, and a long vs short column chart.
3. **Deal drill-through**: from any deal to its versions in `dim_deal`.

## 5. Row-level security (Lesson 33)
1. Create a table `security_desk` with columns `user_email`, `portfolio` (enter it manually or load from a CSV).
2. Relate `security_desk[portfolio]` to `dim_portfolio[portfolio]`.
3. Modeling > Manage roles > role `DeskUser` with filter on `security_desk`: `[user_email] = USERPRINCIPALNAME()`.
4. Test with **View as > DeskUser** plus a test email.

## 6. Going real-time (Lesson 34)
Stream `etrm.trades.v1` (Kafka/Event Hubs) into Fabric **Eventstream**, land it in an **Eventhouse** (KQL), and build a **Real-Time Dashboard** for intraday positions labelled "indicative". Keep the official EOD P&L in this star schema.
