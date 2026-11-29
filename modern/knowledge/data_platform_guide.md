---
title: NorthStar data platform guide
access: all
---
# NorthStar data platform guide

## Medallion layers
Bronze holds raw trade events and vendor files as received. Silver holds cleaned, deduplicated current deal versions with units converted to MWh and times in UTC. Gold holds fact_position and fact_pnl for Power BI and AI.

## Power BI refresh
The official P&L dashboard refreshes after EOD sign-off, usually by 07:00 local time. Intraday position dashboards read the streaming layer and are labelled indicative.
