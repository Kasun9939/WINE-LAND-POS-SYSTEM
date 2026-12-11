# KiwiTill – POS system for NZ retail (Java desktop + Spring Boot + MuleSoft)

A point-of-sale and retail management system for a New Zealand liquor / convenience store.

![Command Centre](kiwitill-desktop/docs/screenshots/02-command-centre.png)

| Folder | What it is | Tech |
|---|---|---|
| `kiwitill-desktop` | **The till** – desktop app the cashier uses: Command Centre, Point of Sale, End of Day, Inventory, Reporting & refunds, Members, Maintenance | Java 21, Swing, built-in HttpClient |
| `kiwitill-server` | **The back end** – REST API and database: GST, cash rounding, stock, refunds, reports | Java 21, Spring Boot 3, JPA, H2 / MySQL |
| `mulesoft` | **Integrations** – nightly end-of-day journal to accounting, hourly low-stock purchase orders | MuleSoft Mule 4, DataWeave |

```
  Desktop till (Swing)  ──REST/JSON──►  Spring Boot server :8080  ──►  MySQL (or H2)
                                              ▲
                                              │ REST
                                       Mule app :8081  ──►  accounting system / supplier system
```

The desktop till also has a **Demo mode** with built-in sample data, so it runs on its own with no server.

> Portfolio project. Store, products, members and staff are sample data.

---

# How to run it, step by step

## Step 1 – Install Java 21 (once)

1. Download **Temurin JDK 21** (Windows x64 `.msi`) from adoptium.net and install it.
   On the installer's custom setup screen, turn on **"Set JAVA_HOME"** and **"Add to PATH"**.
2. Open a new **Command Prompt** and check:
   ```
   java -version
   javac -version
   ```
   Both should say `21`.

## Step 2 – Run the desktop till in Demo mode (no server needed)

1. Unzip the project, e.g. to `C:\Projects\KiwiTill`.
2. Open the folder `kiwitill-desktop` and **double-click `run.bat`**. A black window compiles the code, then
   the till opens. (Mac/Linux: `./run.sh --demo`.)
3. It will say it can't find the server and ask **"Start in Demo mode instead?"** → click **Yes**.
   (To skip the question, run `run.bat --demo` from Command Prompt.)
4. Sign in: **Priya (Manager) PIN 1234**, or **Sam (Cashier) PIN 1111**.
5. You're on the **Command Centre**. Use the big buttons or the function keys:

| Key | Screen | Try this |
|---|---|---|
| **F2** | Point of Sale | Double-click *Harbour Lager* → answer the **R18 ID check** → type `9421000000127` in the scan box and press Enter (barcode) → type `0211` in the member box and press Enter → **F4 Cash** → `Exact` or `$50` → **Complete sale** → receipt. Then try **F8 EFTPOS** with "Simulate a declined card". Spend over $200 to get a **TAX INVOICE**. |
| **F3** | End of Day | See net sales, GST, EFTPOS, expected cash; type the counted cash to see over/short; **Print Z report** |
| **F5** | Inventory | Low-stock rows are highlighted; double-click a row to adjust stock (manager) |
| **F6** | Reporting | Pick a receipt → **Reprint** or **Refund items...** (manager PIN 1234) |
| **F7** | Members | Search and sign up loyalty members |
| **F9** | Maintenance | Switch between the server and Demo mode, test the connection |

Point of Sale keys: `Enter` add · `↑↓` pick product · `F4` cash · `F8` EFTPOS · `F11` member · numpad `+`/`-` quantity · `Del` remove line · `F10` void · `Esc` close.

### Or run it from an IDE (like your Pharmacy Management System)
- **IntelliJ IDEA**: *File → Open* → select `kiwitill-desktop/pom.xml` → *Open as Project*. Open
  `src/main/java/nz/kiwitill/desktop/KiwiTillDesktop.java` → click the green ▶ next to `main`.
  For demo mode: *Run → Edit Configurations → Program arguments:* `--demo`.
- **NetBeans**: *File → Open Project* → select the `kiwitill-desktop` folder (it's a Maven project) →
  right-click → *Run*. For demo mode: *Properties → Run → Arguments:* `--demo`.

## Step 3 – Run the Spring Boot server (real data)

1. Install **Maven**: easiest is to use IntelliJ (it has Maven built in). Or download Apache Maven, unzip it,
   and add its `bin` folder to PATH; check with `mvn -v`.
2. Start the server:
   - **IntelliJ**: open `kiwitill-server/pom.xml` as a project → run `KiwiTillApplication`.
   - **Command Prompt**:
     ```
     cd C:\Projects\KiwiTill\kiwitill-server
     mvn spring-boot:run
     ```
3. Wait for `Started KiwiTillApplication`. Check in a browser:
   - http://localhost:8080/api/store → store details as JSON
   - http://localhost:8080/swagger-ui.html → every API endpoint, which you can try out
4. The server uses an in-memory **H2** database with sample products. It resets when you stop it.
   Step 5 switches it to MySQL.

## Step 4 – Connect the desktop till to the server

1. Keep the server running. Start the till again with `run.bat` (no `--demo`).
2. This time it connects straight away. The Command Centre shows **"● Connected: Server http://localhost:8080"**.
3. Make a sale on the till, then open http://localhost:8080/api/sales in the browser. Your sale is there,
   saved by the server. (If the server is on another PC, set its address in **F9 Maintenance**.)

## Step 5 – Use MySQL with XAMPP / phpMyAdmin (optional, same as the PMS)

1. Start **XAMPP** → start **MySQL** (and Apache for phpMyAdmin).
2. Open http://localhost/phpmyadmin → **User accounts → Add user account**:
   user name `kiwitill`, host `localhost`, password `kiwitill`, tick
   **"Create database with same name and grant all privileges"** → Go.
3. Start the server with the MySQL profile:
   ```
   cd C:\Projects\KiwiTill\kiwitill-server
   mvn spring-boot:run -Dspring-boot.run.profiles=mysql
   ```
   Spring creates the tables (`product`, `sale`, `sale_line`, `loyalty_member`) and loads the sample
   products. You can browse them in phpMyAdmin. Data now stays after a restart.

## Step 6 – Run the MuleSoft integration

Full explanation in [`mulesoft/README.md`](mulesoft/README.md). In short:

1. Install **Anypoint Studio** (free MuleSoft account needed).
2. *File → Import → Anypoint Studio project from File System* → `mulesoft/kiwitill-integration`.
3. With the KiwiTill server running, right-click the project → **Run As → Mule Application**.
4. Open http://localhost:8081/sync/eod. Mule reads today's end-of-day figures from KiwiTill, turns them
   into a balanced accounting journal with **DataWeave**, and posts it to the (mock) accounting system.
5. Open http://localhost:8081/sync/low-stock. Mule sends a purchase order for the low-stock lines.

## Step 7 – Put it on GitHub and LinkedIn

1. Create a GitHub repo `KiwiTill`, then in the `KiwiTill` folder:
   ```
   git init
   git add .
   git commit -m "KiwiTill POS: Swing desktop till, Spring Boot API, MuleSoft integration"
   git branch -M main
   git remote add origin https://github.com/<your-username>/KiwiTill.git
   git push -u origin main
   ```
2. Record a 2–3 minute screen video: sign in → sale with R18 check → cash and EFTPOS → tax invoice →
   refund → end of day → Mule `/sync/eod` result. Add it to your portfolio and LinkedIn **Projects**.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| `'javac' is not recognized` | Java isn't on PATH. Reinstall Temurin with "Add to PATH", then open a **new** Command Prompt |
| `run.bat` says compile failed | `javac -version` must show 21 (not 8 or 11) |
| Till says "Can't reach the KiwiTill server" | Start the server (Step 3) or choose Demo mode; check the address in F9 Maintenance |
| `Port 8080 was already in use` | Another program uses 8080. Stop it, or add `server.port=8090` to `application.properties` and set `http://localhost:8090` in F9 Maintenance and `kiwitill.port` in the Mule `config.properties` |
| MySQL `Access denied` | Re-check Step 5 user/password, or edit `application-mysql.properties` |
| Mule `HTTP:CONNECTIVITY` | The KiwiTill server isn't running on port 8080 |

## How the parts fit (for interviews)

- **Desktop till** (Swing): screens only. Every price, GST amount and stock change comes from the server's API, so the web till, desktop till and integrations all follow the same rules.
- **`PosBackend` interface** with two implementations: `RestBackend` (HTTP + JSON to the server) and `DemoBackend` (in-memory). The screens don't know which one they're using. This is dependency inversion, and it's what makes Demo mode possible.
- **Server**: `CheckoutService` does R18 check → stock check → payment → stock update → loyalty points in **one transaction**, so a declined card saves nothing.
- **MuleSoft**: connects through the REST API (System API), transforms with DataWeave, retries and handles errors.
