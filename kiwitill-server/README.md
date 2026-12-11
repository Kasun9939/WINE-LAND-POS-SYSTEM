# KiwiTill – POS and inventory system for NZ retail

A point-of-sale system for a New Zealand liquor and convenience store, built with **Java 21 and Spring Boot**.
It handles the checkout counter end to end: scanning, R18 ID checks, GST, cash rounding, EFTPOS,
receipts and tax invoices, refunds, stock, loyalty members and the end-of-day cash-up.

> Personal portfolio project. The store, products and members are sample data.

![Checkout screen](docs/screenshots/checkout.png)

| Tax invoice | End of day |
|---|---|
| ![Tax invoice](docs/screenshots/tax-invoice.png) | ![End of day](docs/screenshots/end-of-day.png) |

## Features

| Area | What it does |
|---|---|
| Checkout | Scan a barcode or tap a product key, change quantities, void a sale |
| R18 ID check | The first alcohol item in a sale asks the cashier to confirm the customer is 18+; the server refuses R18 sales without it |
| GST (15%) | Prices are GST-inclusive; GST = 3/23 of the total, shown on every receipt |
| Tax invoice | Sales over $200 print as a tax invoice with the GST-exclusive amount; optional buyer name and identifier (needed over $1,000) |
| Cash rounding | Cash totals round to the nearest 10c (5c rounds down); EFTPOS is charged to the cent |
| EFTPOS | A mock terminal service that approves or declines (swap in a real provider later) |
| Loyalty | Member prices, 1 point per dollar, points reversed on refunds |
| Refunds | Partial refunds against the original receipt, manager PIN, stock goes back on the shelf |
| Inventory | Stock on hand, low-stock alerts, adjustments (delivery, stocktake, damage, theft) |
| End of day | Net sales, GST collected, EFTPOS total, expected cash vs counted cash (over/short) |

## Tech stack

Java 21 · Spring Boot 3.3 (Web, Data JPA, Validation) · H2 / MySQL · JUnit 5 + AssertJ ·
Swagger UI (springdoc) · plain HTML/CSS/JavaScript frontend · Docker Compose · GitHub Actions CI

## Run it

Requires Java 21 and Maven (or use the Maven wrapper from your IDE).

```bash
mvn spring-boot:run
```

- Till screens: http://localhost:8080
- API docs (Swagger): http://localhost:8080/swagger-ui.html
- Database console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:kiwitill`, user `sa`)
- Demo manager PIN: `1234` (set in `application.properties`)

With MySQL in Docker:

```bash
docker compose up --build
```

Run the tests:

```bash
mvn test
```

## API

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/store` | Store name, address, GST number |
| GET | `/api/products?q=` | Search products |
| GET | `/api/products/barcode/{barcode}` | Barcode scanner lookup |
| GET | `/api/products/low-stock` | At or below reorder level |
| POST | `/api/products/{id}/adjustments` | `{ "delta": 12, "reason": "Delivery received" }` |
| POST | `/api/sales/quote` | Price a cart (totals, GST, member savings, rounding); saves nothing |
| POST | `/api/sales` | Complete a sale, returns the receipt |
| GET | `/api/sales?limit=10` | Recent receipts |
| GET | `/api/sales/{receiptNo}` | One receipt |
| POST | `/api/sales/{receiptNo}/refunds` | Refund items (needs manager PIN) |
| GET / POST | `/api/members` | Search / sign up loyalty members |
| GET | `/api/reports/end-of-day?date=2026-12-10` | Z report and cash-up figures |

Example checkout request:

```json
{
  "lines": [ { "productId": 1, "qty": 1 }, { "productId": 12, "qty": 2 } ],
  "memberId": null,
  "paymentMethod": "CASH",
  "cashTendered": 50.00,
  "ageVerified": true
}
```

## Project structure

```
src/main/java/nz/kiwitill
├── KiwiTillApplication.java
├── config/      StoreSettings (store details), ClockConfig (NZ time), DataSeeder (sample data)
├── model/       Product, Member, Sale, SaleLine, PaymentMethod, SaleType   (JPA entities)
├── repo/        Spring Data repositories
├── dto/         Dtos.java – every request/response record in one place
├── service/     CheckoutService, InventoryService, MemberService, ReportService,
│                GstCalculator, CashRounding, MockEftposTerminal, PosException
└── web/         REST controllers + ApiExceptionHandler
src/main/resources/static
├── index.html   the five till screens
├── css/app.css
└── js/          api.js (talks to the backend), app.js (screens), mock-api.js (demo only)
src/test/java    GST, cash rounding and checkout/refund tests
```

---

# Step-by-step build guide

Build it in this order. Each step ends with something you can run and show. Commit after each step.

### Step 1 – Set up the project (day 1)
1. Create the project at start.spring.io: Maven, Java 21, Spring Boot 3.3, dependencies **Spring Web, Spring Data JPA, Validation, H2, MySQL Driver**.
2. Add `springdoc-openapi-starter-webmvc-ui` to `pom.xml` for Swagger.
3. Create a GitHub repo, push the empty project, and add `.github/workflows/ci.yml` so every push runs the tests.

### Step 2 – Products and the barcode lookup
1. Create the `Product` entity (barcode, name, category, GST-inclusive price, member price, stock, reorder level, `r18`).
2. Add `ProductRepository` with `findByBarcode` and a search query.
3. Add `DataSeeder` to load sample products, and `ProductController` with `GET /api/products` and `/barcode/{code}`.
4. Run it and try the endpoints in Swagger.

### Step 3 – GST and cash rounding (test-first)
1. Write `GstCalculatorTest` first: $115.00 contains $15.00 GST; $10.00 contains $1.30.
2. Implement `GstCalculator.gstFromInclusive` = amount × 3 ÷ 23, rounded to the cent. Always use `BigDecimal` for money, never `double`.
3. Write `CashRoundingTest` (10.01→10.00, 10.05→10.00, 10.06→10.10), then implement `CashRounding`.

### Step 4 – Pricing a cart (the quote)
1. Add the request/response records in `Dtos.java` (`CartLine`, `QuoteRequest`, `Quote`).
2. In `CheckoutService.quote`, merge duplicate lines, apply member prices, add up the total, work out GST and (for cash) the rounding.
3. Expose `POST /api/sales/quote`. The till calls this every time the cart changes, so prices are only calculated in one place.

### Step 5 – Completing a sale
1. Add `Sale` and `SaleLine` entities. Copy the product name and price onto the line so old receipts never change.
2. `CheckoutService.checkout` runs in one `@Transactional` method, in this order:
   R18 check → stock check → payment (cash tendered / mock EFTPOS) → save lines → reduce stock → loyalty points → receipt number.
   If anything fails (for example a declined card), nothing is saved.
3. Return a `Receipt` record and add `ApiExceptionHandler` so errors come back as `{"error": "..."}`.

### Step 6 – The checkout screen
1. `index.html` + `app.js`: product keys, scan box, cart with − / + / Remove, totals panel.
2. R18 pop-up on the first alcohol item; the answer is sent as `ageVerified`.
3. Cash pop-up (quick-tender buttons, change due) and EFTPOS pop-up (send to terminal, decline handling).
4. Receipt view: prints "TAX INVOICE" over $200 with GST-exclusive amount and buyer details.

### Step 7 – Refunds
1. `POST /api/sales/{receiptNo}/refunds` checks the manager PIN, checks you're not refunding more than was bought (`refundedQty`), puts stock back and reverses points.
2. Refunds screen: find a receipt, choose quantities, reason, PIN.

### Step 8 – Inventory and members
1. Stock adjustments with a reason, low-stock list (`stockQty <= reorderLevel`).
2. Member search and sign-up (NZ mobile number validation), "use in sale".

### Step 9 – End of day
1. `ReportService.endOfDay` adds up the day's sales and refunds: net sales, GST collected, EFTPOS total,
   expected cash = float + cash sales − cash refunds.
2. Screen: enter the counted cash and show over/short.

### Step 10 – MySQL, Docker and tests
1. `application-mysql.properties` + `docker-compose.yml` run the app against MySQL 8.
2. `CheckoutServiceTest` covers the business rules: no sale without ID check, cash change and stock, member pricing, declined card saves nothing, refund PIN and limits.

### Step 11 – Next steps (good for interviews)
- **Security:** Spring Security with JWT login and roles (CASHIER, DUTY_MANAGER, ADMIN) instead of a single PIN.
- **Integration (MuleSoft):** a Mule flow that calls `GET /api/reports/end-of-day`, transforms it with DataWeave into an accounting journal or head-office CSV, and posts it to a mock endpoint with error handling.
- **Purchase orders:** create supplier orders for low-stock items and receive them into stock.
- **Deploy:** host the Docker image on a cloud service and link the live demo here.

## NZ rules used in this project

- GST is 15% and shelf prices include it, so GST is 3/23 of a GST-inclusive amount.
- Since 1 April 2023, "tax invoices" are called *taxable supply information*. For supplies over $200 a GST-registered buyer can ask for it; over $1,000 it must also show the buyer's name and an identifier.
- NZ has no 5c coin, so cash totals are rounded to 10c. Each business sets its own policy for exact 5c amounts.
- Alcohol can't be sold to anyone under 18.

These are simplified for a portfolio project; a real store should confirm its obligations with IRD and its licensing authority.
