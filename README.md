# MiniEndur Lab — ETRM Unlocked

A free, Endur-style development environment for the **ETRM Unlocked OpenJVS & OpenComponents MasterClass**.
It runs on any Windows laptop with only a JDK. You don't need an Endur licence, a database or internet access.

> **About this project:** MiniEndur is an **Endur-style ETRM development platform** that I designed and built from scratch in Java. It implements the core concepts of Endur development (ab_tran, deal vs tran numbers, statuses, Tables, scripts, ops services) with its own trade engine and OpenJVS-style and OpenComponents-style APIs. It is an independent, clean-room project: it is **not** ION/Openlink software and contains no vendor code. Class names were chosen to feel familiar, but always check the real API docs on a client project.

## 1. Install (Windows, 10 minutes)

1. Install **JDK 17 or newer** (Eclipse Temurin or Oracle JDK). Tick "Add to PATH".
2. Open **Command Prompt** and check it works: `java -version` and `javac -version`.
3. Unzip this folder, for example to `C:\ETRM\MiniEndur`.
4. `cd C:\ETRM\MiniEndur`, then run `build.bat`. You should see `BUILD OK`.
5. Run `run.bat` to open the interactive menu.

You can also open the folder in **IntelliJ IDEA Community** or **VS Code** (with the Java Extension Pack). Mark `src` as the source root.

## 2. Commands

| Command | What it does |
|---|---|
| `run.bat` | Interactive menu (blotter, history, SQL, book, validate, reset) |
| `run.bat blotter` | Current version of every deal |
| `run.bat history 1003` | Every version (tran_num) of deal 1003 |
| `run.bat run Day01_HelloJvs` | Run a script from `src/scripts` |
| `run.bat sql SELECT * FROM party` | Run a query |
| `run.bat reset` | Restore the NorthStar Energy seed data |

## 3. What's inside

```
data/                 CSV "database" tables (ab_tran, ab_tran_info, party, portfolio)
data/seed/            clean copy used by reset
src/lab/openjvs/      OpenJVS-style API: Table, DBaseTable, Transaction, IScript, OException ...
src/lab/oc/           OpenComponents-style API: Session, Context, TradingFactory, Transaction,
                      AbstractGenericScript, AbstractTradeProcessListener ...
src/minendur/         the engine: TradeService (book / amend / process), MiniSql, console app
src/scripts/          course scripts — this is where YOU write code
```

## 4. Day 1 exercises

1. `run.bat blotter` — how many deals are current? Which ones are not Validated?
2. `run.bat history 1009` — why does deal 1009 have three tran_nums?
3. `run.bat run Day01_HelloJvs Day01_HelloOC` — list three differences between the two scripts.
4. `run.bat run Day01_OpsServiceDemo` — why was the second deal blocked?
5. Delete the `deals.destroy();` line in `Day01_HelloJvs`, rebuild, run it again, and read the warning.

## 5. SQL supported by MiniSql

`SELECT [DISTINCT] cols | * | SUM() COUNT(*) MIN() MAX() AVG() [AS x] FROM t [alias] [JOIN t2 alias ON a.c = b.c] [WHERE ... AND ...] [GROUP BY ...] [ORDER BY col [DESC]]`
Operators: `= != <> > < >= <= LIKE NOT LIKE IN (...)`.
On Day 8 we load these same CSVs into a real database (H2 or SQL Server Express) for full SQL practice.

## 6. Key rules the lab enforces (and interviewers ask about)

- **deal_tracking_num** never changes. Each **amendment** creates a new **tran_num**, bumps `version_number`, marks the old version `Amended` and sets `current_flag = 0` on it.
- Only process the **current** version. Historical versions are read-only.
- OpenJVS Tables are **1-based** and must be **destroy()-ed**. OC tables are **0-based** and **AutoCloseable**.
- Pre-process ops services can **block** a status change. Post-process services run **after** the save.

## 7. Modern stack + AI lab (`modern/` folder)
The `modern/` folder is the second half of the course. It's a Python lab that streams MiniEndur trades through Kafka-style events into a Redis-style cache, builds a SQL star schema for Power BI, and adds AI: forecasting, anomaly detection, chat-to-deal capture, RAG, an MCP server and a triage agent. Start with `modern/README.md`.
