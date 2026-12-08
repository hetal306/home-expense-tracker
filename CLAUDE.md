# CLAUDE.md — Home Expense Tracker

Context for Claude Code. Read this first in every session.

## What this project is

A household expense tracker, built step by step as a GitHub portfolio project
for QA/SDET job interviews in Germany.

- Imports bank and credit card statements as **PDF** (Sparkasse account statements,
  credit card monthly bills; HDFC India later). No CSV for now.
- Categorises transactions automatically and learns from manual fixes.
- Reads grocery receipts item by item (photo or PDF e-receipt).
- Tracks price history per product per shop and finds the cheapest shop.
- If a price is clearly below the usual price, asks "Was this on offer?"
  Offers are excluded from the "usual price" average.

Full roadmap doc (Claude Docs): https://claude.ai/artifact/PagYivdNGH6kcs9XkJw1Ny

## How I want to work (important)

- **One step at a time.** Give one step, wait for my result, then the next.
- **Explain from scratch.** Don't assume prior knowledge of Spring, Docker, React etc.
- **Full working code**, with comments explaining what each part does.
- **Show the manual equivalent** for API work (curl / Postman / browser / psql),
  so I can see what the code does by hand.
- Include a "make it fail on purpose" check for new tests where it makes sense.
- Every step ends with a commit; every phase ends with green CI.
- Ask before making large changes; I want to type and understand the code myself.

## My background (so you can pitch explanations right)

- Strong: Java, Selenium, REST Assured, TestNG, Postman, JMeter, Jenkins,
  SQL (SQL Server), Maven/Gradle, Jira. QA/SDET background.
- Basic/new: Spring Boot, Docker, GitHub, GitHub Actions, Playwright.
- No experience yet: React/TypeScript, building backend apps (I have tested them, not built them).

## Tech stack (decided)

| Layer | Choice |
| --- | --- |
| Language | Java 21 (Homebrew JDK on macOS, Apple Silicon) |
| Backend | Spring Boot 4.x (generated on start.spring.io, Dec 2026) |
| Build | Gradle, Groovy DSL (`./gradlew`) |
| Database | PostgreSQL 17 in Docker Compose |
| DB migrations | Flyway (`src/main/resources/db/migration`) |
| Statement parsing | Apache PDFBox (text extraction + per-bank line parsing) |
| Tests | JUnit 5, REST Assured 6.3.0, Testcontainers (postgres:17) |
| CI | GitHub Actions (`.github/workflows/ci.yml`) |
| Frontend (later) | React + TypeScript (Vite) |
| Receipts (later) | AI vision model; Tesseract OCR as fallback |
| IDE | IntelliJ IDEA |

## Current state — Phase 1 in progress (Dec 2026)

Repo: `home-expense-tracker` on GitHub (public), branch `main`, CI green.
Package: `io.github.hetal306.home_expense_tracker` (group `io.github.hetal306` in `build.gradle`).

Code layout (package by feature, all under the root package so Spring scans it):
- `account/` — `Account`, `AccountType` (CHECKING, CREDIT_CARD), `AccountRepository`
- `importing/` — `StatementImport` (table `imports`), `ImportStatus` (PENDING, COMPLETED, FAILED),
  `StatementImportRepository` (`existsByFileHash`)
- `transaction/` — `Transaction`, `TransactionRepository`
  (`findByAccountIdAndBookingDateBetweenOrderByBookingDateAsc`, `existsByAccountIdAndFingerprint`),
  `Fingerprint`
- Tests: all in the root test package (`src/test/java/.../home_expense_tracker/`)

Phase 1 done:
- 1.0 Decided PDF import instead of CSV; CLAUDE.md added
- 1.1 `V1__create_accounts_imports_transactions.sql`: `accounts`, `imports` (file_hash UNIQUE,
  period, opening/closing balance, status CHECK, CHECK period_end >= period_start),
  `transactions` (booking_date, amount NUMERIC(12,2) negative = out, description TEXT,
  fingerprint VARCHAR(64), UNIQUE(account_id, fingerprint), index on (account_id, booking_date)).
  Generic columns only; layout-specific columns (value date, foreign currency…) come in a later
  migration once the PDF layouts are known.
- 1.2 `Account` entity + `AccountRepositoryTest` (save/load, duplicate name rejected)
- 1.3 `StatementImport` entity, `@ManyToOne(LAZY)` to Account, `markCompleted`/`markFailed`
  instead of setters + `StatementImportRepositoryTest` (pending + linked, same file twice rejected,
  balances stored via dirty checking, period end before start rejected)
- 1.4 `Transaction` entity, `@ManyToOne(LAZY)` to Account and StatementImport; the account is
  taken from the import in the constructor (can't mismatch) + `TransactionRepositoryTest`
  (links, duplicate fingerprint rejected, same fingerprint OK on another account,
  month query with boundary values and order)
- 1.5 `Fingerprint.of(date, amount, description, occurrence)`: SHA-256 of
  `yyyy-MM-dd|amount(2 decimals)|NORMALISED DESCRIPTION|occurrence`; plain unit tests in
  `FingerprintTest` incl. a golden value. Never change the algorithm once real data is stored.

Repository-test pattern: `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`
+ `@Transactional` (rollback per test); `entityManager.flush()` + `clear()` before reading back;
`saveAndFlush` + `DataIntegrityViolationException` for constraint tests.

Phase 0 done:
- 0.1 Tools: JDK 21, Git, Docker Desktop (Homebrew cask `docker-desktop`), IntelliJ, `gh` CLI
- 0.2 Project generated with: Spring Web, Spring Data JPA, PostgreSQL Driver,
  Flyway, Validation, Actuator, Testcontainers
- 0.3 Opened in IntelliJ, first `./gradlew build` OK
- 0.4 `compose.yaml`: service `postgres`, image `postgres:17`, container `expense-db`,
  DB `expenses`, user/password `expense`/`expense` (local only), port 5432, volume `expense-data`
- 0.5 `/actuator/health` with `management.endpoint.health.show-details=always`;
  tested 200 UP, 503 DOWN (DB stopped), recovery
- 0.6 `HealthEndpointTest`: `@SpringBootTest(RANDOM_PORT)` + `@Import(TestcontainersConfiguration.class)`
  + REST Assured; asserts status 200, `status` UP, `components.db.status` UP, database PostgreSQL;
  uses `.log().ifValidationFails()`
- 0.7 `.gitignore` blocks `private-data/`, `.env`, `*.env`; pushed with `gh repo create`
- 0.8 GitHub Actions: checkout@v7, setup-java@v5 (temurin 21), gradle/actions/setup-gradle@v6, `./gradlew build`
- 0.9 README with CI badge, run instructions, roadmap, privacy note

`application.properties`:
```properties
spring.application.name=home-expense-tracker
spring.datasource.url=jdbc:postgresql://localhost:5432/expenses
spring.datasource.username=expense
spring.datasource.password=expense
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
management.endpoint.health.show-details=always
```

## NEXT STEP: Phase 1, Step 1.6

1.6: `StatementParser` interface (the common "plug" for every bank's PDF parser),
tested with a fake PDF generated in the test with PDFBox, so no real statement is needed yet.

Still open (I skipped it for now, Dec 2026), needed before the real Sparkasse / credit card
parsers (not for 1.6):
- **Which credit card** it is (issuing bank / card name) — decides the bill's PDF layout.
- The layout of each real PDF — Sparkasse Kontoauszug and the credit card monthly bill:
  transaction table column headings, date and amount formats, summary fields
  (period, opening/closing balance, total due), whether the text is selectable.
Ask me for these with made-up values (no real data); I run `pdftotext -layout` locally.

## Roadmap (12 weeks, evenings/weekends)

- **Phase 1 — Statement import (PDF):** V1 tables; JPA entities; anonymised sample PDFs
  (made-up data, generated for tests); common `StatementParser` interface;
  Sparkasse PDF parser (Apache PDFBox); credit card PDF parser; HDFC PDF parser later;
  balance check (opening balance + sum of transactions = closing balance);
  duplicate detection via fingerprint (date + amount + description);
  `POST /api/imports` (multipart PDF upload); `GET /api/transactions`
  (month/account filters); REST Assured tests incl. bad/empty/non-PDF/scanned files.
- **Phase 2 — Categorisation:** default categories; rules table ("contains REWE → Groceries");
  rule engine on import; `PATCH /api/transactions/{id}`; manual fix creates a rule;
  `GET /api/summary?month=YYYY-MM`.
- **Phase 3 — Receipts:** receipts + receipt_items (V2); 10–15 private test receipts;
  receipt reader interface (AI vision → JSON), Tesseract fallback; discount lines;
  `POST /api/receipts`; link receipt to statement line (shop + date + total);
  phone-friendly upload page; accuracy test.
- **Phase 4 — Products & price history:** products, shops, product_aliases, prices (V3);
  name normalisation (e.g. "BIO VOLLM 3,8%" → organic whole milk); fuzzy matching with score;
  review screen for uncertain matches; pack size → price per kg/l; price points.
- **Phase 5 — Comparison & offers:** usual price = median of non-offer prices;
  `GET /api/products/{id}/comparison`; price ≥15% below usual → "Was this on offer?";
  yes → tag as offer, exclude from usual price; receipt discount lines auto-tag;
  offer pattern ("on offer at Kaufland ~every 3 weeks"); edge-case tests.
- **Phase 6 — Dashboard:** React + TS (Vite); upload page; transactions table;
  charts by category / month / merchant; budgets; grocery view; offer-questions inbox.
- **Phase 7 — Polish:** Playwright E2E; 3 months of made-up sample data;
  one-command `docker compose up` for DB + backend + frontend; README with screenshots;
  final CI with test report.
- **Later:** split spending per person, shopping list by cheapest shop, monthly summary.

## Rules

- **Never commit real statements or receipts.** Real files go in `private-data/` (git-ignored).
  Sample data (made up) goes in `src/test/resources/samples/`.
- Tables are created only by Flyway; Hibernate only validates (`ddl-auto=validate`).
- Keep Testcontainers image version equal to `compose.yaml` (postgres:17).
- Don't hard-code secrets; local dev password only.

## Gotchas already hit (don't repeat)

- Spring Boot 4 + REST Assured 5.x → NullPointerException (Groovy 5 / Jackson 3).
  Use REST Assured **6.x** (6.3.0) with an explicit version in `build.gradle`.
- `@LocalServerPort` moved package in Spring Boot 4 — let IntelliJ import it.
- Docker Desktop on Apple Silicon: Rosetta install may fail; not needed for this project.
- **Shared Mac:** two GitHub accounts. Git identity is set per repo (no `--global`).
  Run `gh auth status` before pushing; `gh auth switch` if the wrong account is active.
- "Couldn't connect to server" on 8080 = app not running; 503 = app up but DB down.
- Docker Desktop must be running for `docker compose`, Testcontainers and `./gradlew test`.
- Use `VARCHAR`, not `CHAR`, in migrations: Hibernate `validate` rejects `CHAR` columns for `String`.
- The entity for table `imports` is `StatementImport`, not `Import`: `Import` would clash with
  Spring's `@Import` in tests. Package is `importing` (`import` is a Java keyword).
- Identity ids have gaps (failed inserts use up numbers): never assert `id == 1`.
- `BigDecimal`: assert with `isEqualByComparingTo`, not `isEqualTo` (1234.5 ≠ 1234.50 for equals).
- Spring errors: read the `Caused by:` chain from the bottom; when many tests fail, look at the first.

## Useful commands

```bash
docker compose up -d          # start DB
docker compose ps             # check DB
docker compose stop           # pause DB (keeps data)
docker compose down -v        # delete DB + data (clean start)
./gradlew bootRun             # run app on :8080
./gradlew test                # run tests
./gradlew clean test --info   # verbose test run
open build/reports/tests/test/index.html
curl -i http://localhost:8080/actuator/health
docker exec -it expense-db psql -U expense -d expenses
gh run watch                  # watch CI
```
