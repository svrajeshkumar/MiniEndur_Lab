---
title: Endur concepts for support engineers
access: all
---
# Endur concepts for support engineers

## Deal number vs tran number
The deal tracking number identifies the business trade and never changes. Each amendment creates a new tran number (a new version). Only the version with current_flag = 1 is live. Reports that forget this filter double count positions.

## Transaction statuses
Common statuses are New, Pending, Validated, Amended, Cancelled and Matured. Risk normally counts New, Pending and Validated current versions. Amended marks a superseded historical version.

## Ops services
Pre-process ops services run before a status change and can block it, for example limit checks. Post-process ops services run after the deal is saved, for example publishing a trade event to Kafka through an outbox table.
