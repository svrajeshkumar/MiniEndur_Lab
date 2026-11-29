"""EOD triage agent (Lesson 52): observe -> gather evidence with read-only tools -> hypothesise -> recommend.

Deterministic plan by default (so it runs offline and is easy to test). With ANTHROPIC_API_KEY set,
an LLM writes the final summary from the SAME evidence. Every recommended action needs human approval.
"""
from __future__ import annotations

import os
import re

from . import tools


def triage(log_name: str = "eod_failure_2026-11-26.log") -> dict:
    steps, evidence = [], {}
    log = tools.read_incident_log(log_name)
    steps.append(f"read_incident_log -> {len(log['problems'])} WARN/ERROR lines")
    evidence["log"] = log["problems"]

    curve = next((l for l in log["problems"] if "load_curves" in l and "INCOMPLETE" in l), None)
    breach = next((l for l in log["problems"] if "pnl_check" in l and "BREACH" in l), None)
    hypotheses = []
    if curve:
        idx = re.search(r"index=(\S+)", curve).group(1)
        hypotheses.append(f"Incomplete {idx} curve made valuation use missing/stale prices")
        kb = tools.search_knowledge(f"{idx} curve incomplete stale price points loaded")
        steps.append(f"search_knowledge('{idx} curve incomplete') -> {kb[0]['citation'] if kb else 'nothing'}")
        evidence["runbook"] = kb[:1]
    if breach:
        pf = re.search(r"portfolio=(\S+)", breach).group(1)
        pos = tools.get_positions(pf)
        steps.append(f"get_positions('{pf}') -> {len(pos['positions'].get(pf, {}))} delivery months")
        evidence["positions"] = pos["positions"].get(pf, {})
        hypotheses.append(f"P&L breach on {pf} is likely a curve artefact, not real trading P&L")

    actions = [
        {"action": "Reload the TTF curve from the vendor file and re-run curve validation", "requires_approval": True},
        {"action": "Re-run the valuation step only, then re-run the P&L control", "requires_approval": True},
        {"action": "Do not publish P&L until the curve owner signs off (runbook EOD-CURVE-001)", "requires_approval": False},
    ]
    report = {"incident": log_name, "steps": steps, "hypotheses": hypotheses, "recommended_actions": actions,
              "evidence": evidence, "autonomy": "recommend-only: no tool can change the system"}
    if os.environ.get("ANTHROPIC_API_KEY"):
        report["llm_summary"] = _summarise(report)
    return report


def _summarise(report: dict) -> str:  # pragma: no cover - needs an API key
    import json
    import urllib.request
    body = {"model": os.environ.get("NS_LLM_MODEL", "claude-sonnet-5-5"), "max_tokens": 300,
            "system": "You are an ETRM support engineer. Summarise the triage in 5 lines using ONLY the evidence given.",
            "messages": [{"role": "user", "content": json.dumps(report)}]}
    req = urllib.request.Request("https://api.anthropic.com/v1/messages", data=json.dumps(body).encode(),
                                 headers={"x-api-key": os.environ["ANTHROPIC_API_KEY"], "anthropic-version": "2023-06-01",
                                          "content-type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read())["content"][0]["text"]
