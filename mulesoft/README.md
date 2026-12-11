# MuleSoft integration for KiwiTill

## What is MuleSoft?

A shop's till never works alone. Sales have to reach the **accounting system**, low stock has to reach
the **supplier**, online orders have to reach the **till**. Writing custom code between every pair of
systems gets messy fast. **MuleSoft** (Anypoint Platform) is an *integration platform*: you build small
"Mule applications" that sit in the middle, pull data from one system, reshape it, and push it to another.

The main pieces:

| Piece | What it is | In this project |
|---|---|---|
| **Anypoint Studio** | The IDE (built on Eclipse) where you drag and drop flows | Where you open and run this project |
| **Mule runtime** | The engine that runs Mule apps (inside Studio, on a server, or on CloudHub) | Runs on your PC on port 8081 |
| **Flow** | A pipeline: a *source* (trigger) then steps | 6 flows below |
| **Connector** | A ready-made block that talks to a system (HTTP, Database, Salesforce, SAP, Xero...) | HTTP connector |
| **DataWeave** | MuleSoft's language for transforming data (JSON, XML, CSV, Java...) | `.dwl` files in `src/main/resources/dwl` |
| **Error handling** | What happens when a step fails: retry, log, stop | `until-successful` + error handler |

## How it connects to KiwiTill

KiwiTill already has a **REST API** (the Spring Boot server). MuleSoft connects through that API,
never straight into the database, so the till's rules (GST, stock) always stay in one place.

```
 KiwiTill desktop till ──REST──►  KiwiTill server (Spring Boot, :8080) ──► MySQL / H2
                                        ▲
                                        │ REST (HTTP connector)
                                        │
                              Mule app (:8081)
                        ┌───────────────┴────────────────┐
             nightly end-of-day                  hourly low-stock check
           DataWeave → journal                   DataWeave → purchase order
                        │                                │
                        ▼                                ▼
          Accounting system (mock)            Supplier system (mock)
```

This is the classic **Extract → Transform → Load** pattern, and in MuleSoft's "API-led connectivity"
terms the KiwiTill API is a *System API* and these flows are *Process* integrations.

## The flows

| Flow | Trigger | What it does |
|---|---|---|
| `eod-sync-scheduled` | Every night 11:30pm NZ (cron) | Runs the end-of-day sync for today |
| `eod-sync-manual` | `GET http://localhost:8081/sync/eod?date=2026-12-10` | Same, for testing |
| `eod-sync` (sub-flow) | | 1. `GET /api/reports/end-of-day` from KiwiTill · 2. DataWeave turns it into a double-entry journal (EFTPOS, cash, sales excl GST, GST payable, rounding) · 3. checks debits = credits, otherwise raises `KIWITILL:UNBALANCED_JOURNAL` · 4. `POST` to accounting with up to 3 retries |
| `low-stock-scheduled` | Every hour | Runs the low-stock check |
| `low-stock-manual` | `GET http://localhost:8081/sync/low-stock` | Same, for testing |
| `low-stock-reorder` (sub-flow) | | `GET /api/products/low-stock` → if any, DataWeave builds a purchase order (order up to 2 × reorder level) → `POST` to supplier |
| `mock-accounting-system` | `POST /accounting/journals` | Pretends to be the accounting system: logs and replies `POSTED` |
| `mock-supplier-system` | `POST /supplier/purchase-orders` | Pretends to be the supplier: logs and replies `ORDER_RECEIVED` |

`examples/eod-report.json` is a sample KiwiTill report and `examples/journal-expected.json` is the journal
the DataWeave script produces from it. Use them in Studio's DataWeave preview.

## Run it (Anypoint Studio)

1. **Install Anypoint Studio 7** (free, needs a free Anypoint Platform account): download from the MuleSoft
   website, unzip, start `AnypointStudio`. Studio includes its own Mule runtime and Java.
2. **Import the project**: *File → Import → Anypoint Studio → Anypoint Studio project from File System* →
   choose the `kiwitill-integration` folder → Finish. Studio downloads the HTTP connector the first time
   (needs internet). If it offers newer runtime or connector versions, accept.
   *If the import complains:* create a new Mule project called `kiwitill-integration`, then copy in
   `src/main/mule/kiwitill-integration.xml` and everything under `src/main/resources`, and add the
   **HTTP** module from the Mule Palette (*Add Modules*).
3. **Start the KiwiTill server first** (`mvn spring-boot:run` in `kiwitill-server`, port 8080).
4. In Studio, right-click the project → **Run As → Mule Application**. Wait for `DEPLOYED` in the console.
5. Make a few sales in the desktop till (connected to the server, not demo mode).
6. Open **http://localhost:8081/sync/eod** in a browser. You'll get the accounting reply, e.g.
   `{"status":"POSTED","journalId":"JNL-KT-EOD-2026-12-10","lines":5,"total":450.41}`,
   and the Studio console shows the full journal logged by the mock accounting system.
7. Open **http://localhost:8081/sync/low-stock** to send a purchase order for low-stock items.
8. Try a failure: stop the KiwiTill server and call `/sync/eod` again. The error handler logs
   "Could not reach KiwiTill..." instead of crashing.

## Talking about it in an interview

- "The till exposes a REST API; MuleSoft consumes it with the HTTP connector, so integrations never touch the database directly."
- "DataWeave maps the daily report to a balanced double-entry journal, and the flow refuses to post if it doesn't balance."
- "Calls to outside systems are wrapped in until-successful with a global error handler, so a short outage retries and a real failure is logged clearly."
- "Swapping the mock accounting flow for a real one (e.g. Xero or MYOB) means changing one request config and the DataWeave mapping, not the till."
