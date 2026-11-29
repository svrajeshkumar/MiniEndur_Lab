---
title: NorthStar EOD Failure Runbook
access: all
---
# NorthStar EOD Failure Runbook

## Curve load failure (EOD-CURVE-001)
Symptom: EOD valuation step fails or MTM jumps with no trading activity. Log shows "curve incomplete" or "stale price".
Check: compare the number of curve points loaded today against yesterday for each index. Check the market data feed status and the vendor file arrival time.
Fix: reload the missing index from the vendor file, re-run curve validation, then re-run the valuation step only. Do not publish P&L until the curve owner signs off.

## Simulation engine timeout (EOD-SIM-002)
Symptom: simulation step exceeds 90 minutes or grid engines show as unavailable.
Check: grid engine status, queue depth, database blocking sessions, and whether a new large scenario was added.
Fix: restart failed engines, move ad-hoc jobs off the EOD queue, and re-submit the failed batch. Escalate to infrastructure if more than two engines are down.

## Ops service blocking all trades (OPS-BLOCK-003)
Symptom: traders report every deal is rejected with the same pre-process message after a deployment.
Check: the ops service log for the rule name, the last deployment time, and the limits configuration table.
Fix: disable the faulty ops service through the service switch (requires approval from the trading desk head), roll back the deployment, and book urgent trades using the approved manual procedure.

## Kafka consumer lag (INT-KAFKA-004)
Symptom: downstream positions or settlement data are delayed; consumer lag grows on etrm.trades.v1.
Check: consumer group lag per partition, consumer pod health, and poison messages in the dead-letter topic.
Fix: scale consumers up to the partition count, move poison messages to the dead-letter topic, and confirm lag returns to zero. Never delete the topic.

## Redis cache flushed (INT-REDIS-005)
Symptom: position API latency jumps and dashboards show empty positions.
Check: Redis key count and the cache rebuild job status.
Fix: run the position rebuild from the system of record, or replay etrm.trades.v1 from the earliest offset for the position-service group. Label positions as indicative until reconciliation passes.
