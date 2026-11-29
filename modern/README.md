# NorthStar Modern Stack Lab (Lessons 27, 30-56)

This lab shows what real ETRM estates now build around the Endur core: event streaming (Kafka), a cache (Redis), APIs, a lakehouse-style star schema for SQL and Power BI, and an AI layer (forecasting, anomaly detection, GenAI trade capture, RAG, MCP and agents).

It reads the **same `data/` folder** as the Java MiniEndur lab, so a deal you book in MiniEndur flows through here too.

> Learning lab with fictional NorthStar Energy data. It is not ION/Openlink software. The AI parts run **offline** by default. Set `ANTHROPIC_API_KEY` to use an LLM for answers, extraction and summaries.

## Setup on Windows (15 minutes)
1. Install **Python 3.11+** (tick "Add to PATH").
2. In Command Prompt: `cd C:\ETRM\MiniEndur\modern`, then `pip install -r requirements.txt`
3. Run everything: `python run_demo.py`
4. Run the tests: `python -m pytest -q`

**Optional: real Kafka, Redis and Postgres.** Install Docker Desktop, run `docker compose up -d`, then `set NS_MODE=docker` before running. Kafka UI is at http://localhost:8080.

## What each step teaches
| Step | Command | Lesson | What you see |
|---|---|---|---|
| Events | `python run_demo.py events` | 27, 37 | Outbox events keyed by deal go to the same partition, so versions stay in order |
| Cache | `python run_demo.py cache` | 39 | Idempotent consumer: replaying every event changes nothing, and positions reconcile to the ETRM |
| Warehouse | `python run_demo.py warehouse` | 30-35 | Star schema + window-function views; CSVs for Power BI (see `powerbi/POWERBI_GUIDE.md`) |
| REST API | `uvicorn northstar.api:app --reload` | 38 | http://localhost:8000/docs: positions, deal history, P&L |
| Forecast | `python run_demo.py forecast` | 45 | Walk-forward backtest vs naive baseline, P10/P90 coverage (under-covers: discuss calibration) |
| Anomaly | `python run_demo.py anomaly` | 46 | Fat-finger volume and price caught. Deal 1007 is a false positive: an option with small volume. Fix it by adding product type as a feature |
| Trade capture | `python run_demo.py capture` | 47-48 | Chat to a validated deal draft; limits and price sanity block bad trades; inferred years are flagged |
| RAG | `python run_demo.py rag` | 49-50 | Cited answers, permission-aware retrieval (ops can't see contract terms), recall@k eval |
| MCP | `python -m northstar.ai.mcp_server` | 51 | 7 read-only, audited ETRM tools for Claude Desktop / any MCP client |
| Agent | `python run_demo.py agent` | 52 | Triage of a failed EOD: evidence, hypotheses, actions that need human approval |

## Connect the MCP server to Claude Desktop
Add this to `%APPDATA%\Claude\claude_desktop_config.json`, then restart Claude Desktop:
```json
{"mcpServers": {"northstar-etrm": {"command": "python", "args": ["-m", "northstar.ai.mcp_server"], "cwd": "C:\\ETRM\\MiniEndur\\modern"}}}
```
Then ask: "What is NorthStar's TTF position by month?" or "Check a 5,000 MWh DE power trade at 92 for March 2027". Every call is written to `mcp_audit.log`.

## Map to real Azure services
| Lab component | Production equivalent |
|---|---|
| InMemoryBus / Kafka container | Confluent Cloud on Azure, or Azure Event Hubs (Kafka endpoint) |
| DictCache / Redis container | Azure Cache for Redis / Azure Managed Redis |
| SQLite / Postgres star schema | Azure SQL, Fabric Warehouse, or Databricks SQL on Delta tables |
| CSV export to Power BI | Fabric / Power BI semantic model with RLS; Eventhouse for real-time |
| FastAPI | AKS or Azure Container Apps behind Azure API Management with Entra ID |
| BM25 RAG | Azure AI Search hybrid (vector + keyword) with semantic ranker |
| MCP server (stdio) | Streamable-HTTP MCP server with OAuth (Entra ID), private network, audit to Azure Monitor |
| Agent | Agent framework (e.g. Azure AI Foundry Agent Service or Claude Agent SDK) with approvals |
