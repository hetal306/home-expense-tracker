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
| Frontend | React 19 + strict TypeScript 6, Vite, Tailwind CSS 4 (`frontend/`), Node 26 |
| Frontend tests | Vitest + React Testing Library (jsdom), ESLint |
| Receipts (later) | AI vision model; Tesseract OCR as fallback |
| IDE | IntelliJ IDEA |

## Current state — Phases 1 and 2 done, Phase 6 (web app) in progress, step 6.1 done (Dec 2026)

Order changed (decided with me, Dec 2026): the web app comes BEFORE receipts. Phase numbers stay as they are.

Repo: `home-expense-tracker` on GitHub (public), branch `main`, CI green.
Package: `io.github.hetal306.home_expense_tracker` (group `io.github.hetal306` in `build.gradle`).

Code layout (package by feature, all under the root package so Spring scans it):
- `account/` — `Account`, `AccountType` (CHECKING, CREDIT_CARD), `AccountRepository`,
  `AccountNotFoundException` (404)
- `importing/` — `StatementImport` (table `imports`), `ImportStatus` (PENDING, COMPLETED, FAILED),
  `StatementImportRepository` (`existsByFileHash`), PDF extraction, parsers, `BalanceCheck`,
  `StatementImportService`, `StatementImportController` (`/api/imports`)
- `transaction/` — `Transaction`, `TransactionRepository`
  (`findByAccountIdAndBookingDateBetweenOrderByBookingDateAscIdAsc`,
  `findByBookingDateBetweenOrderByBookingDateAscIdAsc`, both `@EntityGraph({"account", "category"})`;
  `existsByAccountIdAndFingerprint`, `findByCategoryIsNull`), `TransactionService`, `TransactionController`
  (`/api/transactions`, GET + PATCH), `TransactionResponse`, `TransactionNotFoundException` (404),
  `Fingerprint`
- `category/` — `Category` (table `categories`), `CategoryKind` (EXPENSE, INCOME, TRANSFER),
  `CategoryRepository` (`findByName`), `CategoryRule` (table `category_rules`), `CategoryRuleRepository`,
  `CategoryRuleMatcher` (pure, static `bestMatch`), `CategorisationService` (`categoriseUncategorised`,
  `learnFrom`), `RulePatternGuesser` (pure, static `guess`), `UnknownCategoryException` (422)
- `summary/` — `MonthlySummary` (record + pure static `of`), `CategoryTotal`, `SummaryService`,
  `SummaryController` (`/api/summary`)
- `web/` — `ApiExceptionHandler`: the ONE `@RestControllerAdvice` for all controllers
- Tests: all in the root test package (`src/test/java/.../home_expense_tracker/`)

Frontend layout (`frontend/src/`, by feature):
- `api/` — `client.ts` (`getJson`, the only `fetch`; `ApiError` from Problem Details,
  `BackendUnreachableError` for no answer or 502/503/504), `expenses.ts` (types copied from the Java
  records: change both together)
- `features/month/` — `MonthPage` (picks loading / error / empty / data), `useMonthData` (summary and
  transactions together, old answers ignored), `useMonthParam` (month in the URL, `?month=YYYY-MM`)
- `components/` — shared parts; `lib/` — euro, date and month formatting, sums in whole cents
- `index.css` — the only stylesheet: Graphite theme as Tailwind tokens (`bg-panel`, `text-muted`…)
- `test/` — setup and fake `fetch`; test files sit next to the code they test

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
- 1.6 PDFBox 3.0.8; `PdfTextExtractor` (PDF bytes → non-blank text lines, sortByPosition;
  `PdfReadException` for not-a-PDF / empty file / no text (scan) / password);
  `StatementParser` interface (`supports(lines)`, `parse(lines)`) working on text lines, so
  parsers are unit-tested with plain strings; records `ParsedStatement`, `ParsedTransaction`.
  Tests generate PDFs with `TestPdfs` (umlauts and € survive extraction).
- 1.7 `BalanceCheck.verify(statement)`: opening + sum of amounts = closing, no tolerance,
  `compareTo` not `equals`; `SKIPPED_NO_BALANCES` if a balance isn't printed;
  `BalanceMismatchException` with the difference.
- 1.8 `AdvanziaCreditCardStatementParser` (`@Component`): regex per line type (period, ALTER SALDO,
  transaction, NEUER SALDO → stop), other lines ignored (BalanceCheck is the safety net);
  amounts and balances negated (bill = bank's view); `StatementParseException` if period or a
  balance is missing. 7 unit tests on made-up lines. Lesson: BalanceCheck can't detect a global
  sign flip (equation stays true), only the explicit sign tests can.
- 1.9 `GermanFormat` (package-private: `DATE`, `AMOUNT` regex parts, `parseDate`, `parseAmount`),
  Advanzia parser refactored to use it. `SparkasseStatementParser`: lines normalised (strip,
  single spaces, split-date repair), multi-line descriptions via a pending transaction, page break
  skipped from `Sparkasse …` footer to `Datum Erläuterung Betrag EUR`, stop at closing balance.
  10 unit tests incl. all three traps. Checked locally on the real PDFs (counts only printed):
  Kontoauszug 17 transactions PASSED, Advanzia 32 PASSED, print view not supported by any parser.
- 1.10 `POST /api/imports` (multipart part `file`, 201 + `ImportResult` JSON).
  `StatementParser.account()` returns `AccountDetails` (Sparkasse → "Sparkasse Giro" CHECKING,
  Advanzia → "Advanzia Mastercard" CREDIT_CARD); account found by name or created on first upload
  (no account in the request). **Decided (Dec 2026): keep the parser picking the account**; revisit
  only if a second account at the same bank appears (then: account in the upload + accounts API).
  `StatementImportService` (`@Transactional`, all checks before the
  first write): empty → hash → `existsByFileHash` → extract → exactly one parser (0 → 422 listing
  supported accounts, >1 → bug, 500) → parse → BalanceCheck → save account/import/transactions.
  Occurrence = count of the same occurrence-1 fingerprint within the statement; a fingerprint already
  stored for the account is skipped (`duplicatesSkipped`). Failed uploads store NOTHING (no FAILED
  row: unknown layout has no account, and a stored hash would block re-upload after a parser fix).
  Error handler (`@RestControllerAdvice` extends `ResponseEntityExceptionHandler`, since 1.11
  `web/ApiExceptionHandler`) →
  Problem Details (`application/problem+json`, title + detail): PdfReadException 400,
  DuplicateImportException 409, UnsupportedStatementException / StatementParseException /
  BalanceMismatchException 422 (+ `difference`), missing part 400, > 1 MB 413.
  `ImportEndpointTest`: 12 REST Assured tests (2 statements, identical lines kept, re-download
  skipped, same file, empty, non-PDF, scan, unknown layout, balance mismatch saves nothing,
  missing part, too large). Make-it-fail: occurrence fixed at 1 → 3 tests fail; balance check moved
  after the saves → still green thanks to `@Transactional` rollback, fails once that is removed too.

Repository-test pattern: `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`
+ `@Transactional` (rollback per test); `entityManager.flush()` + `clear()` before reading back;
`saveAndFlush` + `DataIntegrityViolationException` for constraint tests.

- 1.11 `GET /api/transactions?month=YYYY-MM[&accountId=N]` → 200 JSON array of
  `TransactionResponse` (id, accountId, account, bookingDate, amount, currency, description; no
  fingerprint). `month` required (`YearMonth`, converted by Spring), `accountId` optional (absent =
  all accounts). Month = `atDay(1)`..`atEndOfMonth()` (Between is inclusive). Same-day order = id.
  Missing/invalid month or non-numeric accountId → 400 (Spring's errors, Problem Detail via the
  handler); unknown accountId → 404 (not an empty list, which would look like "no spending");
  empty month → 200 `[]`. Error handler moved to `web/ApiExceptionHandler` (one for the whole app).
  `TransactionEndpointTest`: 9 methods / 13 runs (`@ParameterizedTest` for 5 bad months), data
  arranged via repositories in mixed date order with month-edge dates, leap day 2028-02-29.
  Make-it-fail: last day = 1st of next month → 2 tests fail. `@EntityGraph` removed → tests stay
  green but SQL log shows 3 queries instead of 1 (N+1); tests check results, not query counts.

API-test pattern: `@SpringBootTest(RANDOM_PORT)`, NOT `@Transactional` (the server thread commits),
so `@AfterEach` deletes transactions → imports → accounts (`deleteAllInBatch`); leftovers would
clash with other tests' "Sparkasse Giro" account. `RequestSpecBuilder` with port, base path and
`jsonConfig().numberReturnType(io.restassured.common.config.NumberReturnType.BIG_DECIMAL)` (the
`JsonPathConfig.NumberReturnType` one is deprecated in 6.x); money asserted with `comparesEqualTo`.

Phase 2 done:
- 2.1 `V2__create_categories.sql`: `categories` (name VARCHAR(50) UNIQUE, kind CHECK EXPENSE /
  INCOME / TRANSFER) with 16 defaults inserted by the migration (13 EXPENSE incl. Groceries, Rent,
  Utilities, Bank fees, Cash withdrawal, Other expenses; INCOME: Salary, Other income; TRANSFER:
  Own transfer). TRANSFER = money between own accounts (Giro pays the card bill): left out of the
  monthly summary, or it counts twice. `transactions.category_id` nullable FK (NULL = not
  categorised; every import starts so) + index. `Transaction.category` (`@ManyToOne(LAZY)`, optional),
  `getCategory()`, `categorise(Category)`.
  `CategoryRepositoryTest` (7): defaults/count, kinds, duplicate name, new transaction uncategorised,
  categorise + read back, category in use can't be deleted. Lesson: that last test needs
  `entityManager.clear()` first, else Hibernate refuses in memory (TransientPropertyValueException)
  and the DB foreign key is never reached. Make-it-fail: entity column name ≠ table → all 7 fail
  with "Schema validation: missing column" (ddl-auto=validate); Own transfer as EXPENSE → 1 fails.
- 2.2 `V3__create_category_rules.sql`: `category_rules` (pattern VARCHAR(100) CHECK length >= 2,
  category_id NOT NULL FK, account_id nullable FK, created_at), `UNIQUE NULLS NOT DISTINCT
  (pattern, account_id)` (PostgreSQL 15+; plain UNIQUE lets two NULL-account rules through).
  8 default rules for all accounts: REWE, EDEKA, LIDL, ALDI, KAUFLAND, NETTO, PENNY → Groceries,
  ENTGELTABRECHNUNG → Bank fees (account rules can't be seeded: accounts appear on first upload).
  Decided with me: match = case-insensitive, at the start of a word (since 2.3); winner =
  rule for this account > longer pattern > newer rule (higher id). `CategoryRule` stores the pattern
  normalised (NBSP → space, strip, single spaces, upper case ROOT; separate from Fingerprint's on
  purpose), rejects < 2 chars (IllegalArgumentException). `CategoryRuleMatcher.bestMatch(rules,
  description, accountId)` → Optional (applied on import since 2.3).
  `CategoryRuleRepositoryTest` (7 methods / 11 runs) + `CategoryRuleMatcherTest` (8, rules saved for
  ids, V3 defaults deleted in @BeforeEach and rolled back). Make-it-fail: plain UNIQUE → 1 fails;
  shorter wins → 1 fails; no "account first" → only the "beats even a longer general rule" test
  fails (same-length case passes by luck via "newer wins").
- 2.3 Rules run at the end of every upload: `CategorisationService.categoriseUncategorised()` applies
  them to ALL transactions with `category IS NULL`, any account and month (decided with me: stored ones
  too, so a rule also reaches older months). An existing category is never overwritten (may be a manual
  choice). `ImportResult` + `transactionsCategorised` (of the new rows) and
  `olderTransactionsCategorised`; `TransactionResponse` + `category` (name or null). List query =
  one SELECT, accounts JOIN + categories LEFT JOIN (uncategorised rows must stay in the list).
  `CategorisationEndpointTest` (4, REST Assured): new rows, older rows of another account, existing
  category kept, account rule; cleanup deletes account rules before accounts (FK), V3 defaults stay.
  Make-it-fail: `findAll()` instead of `findByCategoryIsNull()` → 1 fails; rules not run → 3 fail.
  Matching changed from "contains" to word start (decided with me): the character before the match must
  not be a letter or digit, every occurrence is checked ("BREWERY REWE MARKT" matches REWE), not regex
  `\b` (umlauts aren't letters for it by default). ALDI matches "ALDISUED", not "GARIBALDI". The V3 comment still says
  "contains": applied migration, don't edit. Known limits: NETTO matches "NETTOLOHN" (fix: a longer
  rule); a word PDFBox glues to the one before ("GutschriftÜberweisung") is not found.
- 2.4 `PATCH /api/transactions/{id}` with `{"category": "Eating out"}` → 200 `ChangeCategoryResult`
  (transaction, `learnedPattern` or null, `otherTransactionsCategorised`). Optional `"onlyThisOnce": true`
  (decided with me) = change only this transaction, learn no rule; missing/null/false = learn. Missing/blank category or
  unreadable body 400 (detail names the field), unknown id 404, unknown category 422 (lists valid names).
  Decided with me: the APP guesses the rule text, the caller doesn't send it. `RulePatternGuesser`
  (pure): skips Sparkasse booking types, takes max 2 words, stops at a number / "//" / DATUM / SIEHE;
  no guess for only a booking type, PayPal/Klarna without "*SHOP", or < 3 characters → no rule.
  `CategorisationService.learnFrom`: rule for the transaction's ACCOUNT only (a wrong guess stays
  contained, and it beats the general defaults); same pattern again → the rule's category is changed;
  nothing learned if the rules already give this category. Then `categoriseUncategorised()`.
  `RulePatternGuesserTest` (19 runs) + `CategoryCorrectionEndpointTest` (16 runs). Make-it-fail:
  KARTENZAHLUNG not skipped → 8 fail; rule for all accounts → 3 fail; existing rule kept → 1 fails;
  onlyThisOnce ignored → 1 fails.
  Checked locally on the real PDFs (counts only): every transaction got a guess.
  Known limits: no endpoint to list or delete rules yet; a rule ignores the sign (money to and from the same person gets the same category).
  Category names are English; descriptions stay as the bank prints them (fingerprint and rules use them).
- 2.5 `GET /api/summary?month=YYYY-MM[&accountId=N]` → `MonthlySummary` (month, accountId, income,
  expenses (negative), balance, categories, transfersLeftOut). Same month query, parameters and errors as
  GET /api/transactions (bad month 400, unknown account 404, empty month 200 with 0.00 and []).
  TRANSFER left out but counted. Income/expenses by the category's KIND, not the sign (a refund lowers
  Groceries); "Uncategorised" (decided with me: its own line, kind null, always last) goes by sign.
  Lines: biggest absolute total first, then name. Summed in Java from the month's transactions (no
  currency conversion: all accounts are EUR). `MonthlySummaryTest` (7, plain unit, no DB) +
  `SummaryEndpointTest` (6 methods / 8 runs). Make-it-fail: income by sign → 1 fails; transfers counted
  → 3 fail; month ends on the 1st of the next month → 2 fail.

Phase 2 finished with step 2.5.

Phase 6 started:
- 6.1 `frontend/` project and the month view on Overview: month switcher, income / spent / left over, bars
  per category, transactions with search and category filter. Reads `GET /api/summary` and
  `GET /api/transactions`; no backend change. Vite passes `/api` on to `localhost:8080`, so no CORS setup.
  Shows only what the backend delivers: no made-up numbers, no links to pages that don't exist yet.
  Graphite theme, light and dark by system setting; red (`accent`) only for what needs attention
  (uncategorised, errors). Styling only with Tailwind classes; its default palette is switched off.
  No router while there is one page. TypeScript 6, because typescript-eslint doesn't support 7 yet.
  47 tests; they run in time zone America/New_York to catch dates that slip to the day before.
  CI has a second job, `frontend`: `npm ci`, lint, type check, tests, build.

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
spring.servlet.multipart.max-file-size=1MB
management.endpoint.health.show-details=always
```

## NEXT STEP: Phase 6, Step 6.2 — upload in the web app

One "Upload statement" button for every month and account, several files at once. The app finds the month
itself (transactions already go to the month of their booking date; a card bill can fill two months) and
links to it afterwards. An already uploaded statement is rejected: the same file already gives 409; a
re-downloaded one with only known transactions gives 201 with `transactionsImported: 0` today and must
become a rejection too (small backend change).

## Statement layouts and the receipts step (Phase 3, after the web app)

Phase 3 starts with step 3.1, the tables (take the next free migration number; the roadmap's "V2" numbering is old): receipts
(shop, date, total, link to a statement transaction later) and receipt_items (name as printed,
quantity, price, discount lines). Decide the columns with me before writing the migration.

Credit card layout — KNOWN (Dec 2026, checked with the real PDF locally; values below are made up):
- Card: **Advanzia Bank S.A., "Gebührenfrei Mastercard Gold"**. PDF title "RECHNUNG", 2 pages,
  text is selectable; transactions only on page 1 (longer months may spill to page 2: unknown yet).
- What PDFBox (sortByPosition) gives us — columns collapse to SINGLE spaces:
  ```
  Abrechnung vom 02.10.2026 bis 01.11.2026 Rechnung vom 01.11.2026
  Datum Beschreibung Ort Betrag EUR
  ALTER SALDO 1.000,00
  08.10.2026 SUPERMARKT MUSTER Musterstadt 40,00
  10.10.2026 EINZAHLUNG -1.000,00
  15.10.2026 SHOP XY - INR -500,00 (KURS 100,0000) www.shop.example -5,00
  01.11.2026 NEUER SALDO 35,00
  Mindestbetrag fällig am 20.11.2026 25,00
  ```
- Rules: one date `dd.MM.yyyy`; amount = last token, German format `1.234,56`, minus in front.
  **Sign is the bank's view: positive = spending, negative = payment/refund** → the parser must
  negate amounts AND balances for our convention (negative = money out / debt).
  ALTER SALDO (no date) = opening, NEUER SALDO = closing; stop there (ignore Mindestbetrag line).
  Description and Ort (city) can't be split by spacing → description = text between date and
  amount. Foreign currency stays inside the description (`- INR 1000,00 (KURS 100,0000)`).
  Balance check passes on the real bill with these rules (32 transactions).

Sparkasse "Transactions - Print view" (online banking Umsätze export, English UI) — CHECKED
(Dec 2026, real PDF locally; values below made up). NOT the official Kontoauszug:
- Header: `Sparkasse`, branch name, `Transactions - Print view`, IBAN + balance,
  `Number of transactions 20`, `Time Period 01.09.2026-30.09.2026`,
  `Account balance as of 30.09.2026: 1.500,00 EUR *` (top = CLOSING balance).
  Last page ends with `Account balance as of 30.09.2026: 1.000,00 EUR` (bottom = OPENING balance,
  same label and date!). Newest transaction first. "This printout is not legally binding."
- Each transaction is a multi-line block; the one "anchor" line holds both dates (Entry, Value,
  `dd.MM.yy`) and the amount (`-1.234,56 EUR`, minus in front, our sign already):
  ```
  REWE MARKT GMBH
  MUSTERSTADT/DE 05.09.26 05.09.26 -20,00 EUR
  2026-09-04T18:00 Debitk.1 2099-01 | 2026-09-04T18:00
  ```
  Text after `|` repeats the purpose. PDFBox gives NO blank lines between blocks (and
  addMoreFormatting paragraphs are unreliable), so block boundaries can't be found from text lines.
- Verified on the real export: anchor count = "Number of transactions"; bottom balance + sum = top balance.
- Decision: NOT supported for now; we use the official Kontoauszug (below). Maybe later.

Sparkasse Kontoauszug (official, Postfach) — CHECKED (Dec 2026, real PDF locally; made-up values):
- 4 pages: pages 1–2 transactions, pages 3–4 Anlagen (Rechnungsabschluss, Entgeltabschluss) —
  those contain look-alike lines (`Kontostand in EUR am 30.09.2026 1.000,00 +`, `8,00-`): stop at
  the closing balance and never read them.
- What PDFBox gives us (columns sometimes keep runs of spaces):
  ```
  Kontoauszug 10/2026 Seite 1 von 3
  Datum Erläuterung Betrag EUR
  Kontostand am 01.09.2026, Auszug Nr.   7            1.000,00
  03.09.2026 Überweisung online              -700,00
  Vermieter GmbH Miete September DATUM 02.09.2026, 10.00
  UHR -000000001-20260902100000
  15.09.2026 GutschriftÜberweisung                12,00
  Max Freund Essen
   0 1.10.2026 Entgeltabrechnung                -8,00     <- PDFBox glitch: "01.10.2026" split!
  siehe Anlage Nr. 2
  Kontostand am 01.10.2026 um 06:15 Uhr            304,00
  ```
- Rules: transaction line = `dd.MM.yyyy <Buchungsart> <amount>`, amount at end, German format,
  minus in front, already OUR sign (no flip). Following lines until the next transaction = rest of
  the description. Opening = `Kontostand am <date>, Auszug Nr. N <amount>`, closing =
  `Kontostand am <date> um HH:MM Uhr <amount>`. Period = opening date .. closing date.
- Page break between transactions: footer (`Sparkasse <Name>`, address, `Amtsgericht…`), then
  header (`S Sparkasse`, `Kontoauszug 10/2026 Seite 2 von 3`, `Giro … IBAN, Name`,
  `Datum Erläuterung Betrag EUR`) — must NOT be glued onto the previous description.
- Leading-date glitch: on the real PDF a strict date regex misses 1 of 17 transactions → balance
  off by exactly that amount. With the glitch handled: opening + sum = closing exactly.
  `Pflichtinformation / Wert: 30.09.2026  0,00` is a 0,00 transaction (keep it, harmless).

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
- **Phase 6 — Web app (now, before Phase 3):**
  - 6.1 setup + month view (done); 6.2 upload (see NEXT STEP)
  - 6.3 account filter and category change (needs `GET /api/accounts`, `GET /api/categories`), plus:
    a "Needs a category" list: uncategorised transactions of all months, grouped by shop; choosing a
    category there uses the existing PATCH, so the app learns a rule. A "Copy for Claude" button copies
    their descriptions and the category names, without amounts, IBANs and reference numbers, and shows the
    text first; pasted into a Claude Code chat, it gets rule suggestions back
  - 6.4 rules page: see, add and delete rules, add categories (endpoints + UI). A new rule runs on all
    uncategorised transactions, older months included. More default rules for well-known public chains
    (dm, Rossmann, Deutsche Bahn, Shell…) in a new migration
  - Then, each with new backend work: which statements are missing, comparison with a usual month, fixed
    costs, balance forecast with a what-if; Playwright tests in CI
  - Later: budgets, grocery view, offer-questions inbox
- **Phase 7 — Polish:** Playwright E2E; 3 months of made-up sample data;
  one-command `docker compose up` for DB + backend + frontend; README with screenshots;
  final CI with test report.
- **Later:** split spending per person, shopping list by cheapest shop, monthly summary.

## Rules

- **Never commit real statements or receipts.** Real files go in `private-data/` (git-ignored).
  Sample data (made up) goes in `src/test/resources/samples/`.
- **No value from a real PDF in the repo — not even "harmless" ones** (amounts, city, dates,
  times, reference numbers, exchange rates, statement numbers). Examples in CLAUDE.md, tests and
  code comments copy only the line SHAPE and use invented values (Musterstadt, round amounts).
  The repo is public.
- Tables are created only by Flyway; Hibernate only validates (`ddl-auto=validate`).
- Keep Testcontainers image version equal to `compose.yaml` (postgres:17).
- Don't hard-code secrets; local dev password only.
- **The app doesn't call the Claude API** and has no Claude login or MCP (decided Dec 2026): statement data
  must not go to Claude with every statement. I forward only the lines I choose.
- **Personal rules stay in the local database** (made from real transactions, e.g. a landlord's or friend's
  name): never in a migration, test or doc, the repo is public. Migrations only get public chain names.
- Code comments are **project-related only** (decided Dec 2026): what a class/method does in this app,
  business rules (sign convention, statement layouts, PDF traps), links to DB constraints, and "why" notes
  that stop a deliberate choice from being "fixed". No tutorial comments (what `@Entity`, `record`,
  try-with-resources, REST Assured config… mean), no comments that repeat the code, no "later step" notes.
- Never edit an applied Flyway migration, not even its comments (checksum → local DB won't start).
- **Keep README.md current in the same step:** when a step adds or changes a feature, an endpoint or the
  code flow, update the key features, the Mermaid architecture diagram, the API examples and the roadmap.
  Only describe what already works.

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

cd frontend                   # the web app; all npm commands run here
npm ci                        # install the locked versions
npm run dev                   # web app on :5173 (backend must run on :8080)
npm run lint && npm run typecheck && npm test && npm run build   # what CI runs
```
