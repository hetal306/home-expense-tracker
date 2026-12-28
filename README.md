# Home Expense Tracker

Spring Boot API that imports bank and credit card statements from PDF and checks that every cent adds up.

[![CI](https://github.com/hetal306/home-expense-tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/hetal306/home-expense-tracker/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-437291)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-6DB33F)
[![License](https://img.shields.io/github/license/hetal306/home-expense-tracker)](LICENSE)
![Last commit](https://img.shields.io/github/last-commit/hetal306/home-expense-tracker)

> Work in progress: statement import and categorisation are done, receipt scanning is next. See the [roadmap](#roadmap).

![Importing a made-up statement, then uploading the same file again and getting a 409 error](assets/cover.png)

## Problem

Bank and credit card statements arrive as PDFs, each bank with its own layout. Typing them into a spreadsheet takes
time, and a missed or doubled line goes unnoticed. This project reads the PDFs and refuses any statement that
doesn't add up.

## Key features

- **PDF import** for two layouts: Sparkasse account statements (Kontoauszug) and Advanzia credit card bills.
- **Balance check:** opening balance plus all transactions must equal the closing balance, or nothing is saved.
- **No duplicates:** the same file can't be imported twice, and transactions already stored are skipped. Two identical
  payments on the same day are both kept.
- **Automatic categories:** rules such as "REWE → Groceries" run on every upload. A rule matches only at the start of a
  word, so ALDI doesn't match "Garibaldi". Rules also fill in older transactions that have no category yet, and never
  change one that does.
- **Learns from corrections:** set a category by hand and the app guesses the shop name in the description, saves it as
  a rule for that account, and applies it to everything still uncategorised. Add `"onlyThisOnce": true` for a one-off.
- **Monthly summary:** income, spending and a total per category. Money moved between your own accounts (paying the
  card bill) is left out so it doesn't count twice, and uncategorised transactions get their own line.
- **Monthly transaction list** with categories, for all accounts or just one.
- **Clear errors** as [Problem Details](https://www.rfc-editor.org/rfc/rfc9457): 400 unreadable file, 409 already
  imported, 413 file too large, 422 unknown layout, unknown category or balance mismatch.

## Architecture

```mermaid
flowchart TD
    Client([Client])

    Client -->|POST /api/imports| ImportController[StatementImportController]
    ImportController --> ImportService[StatementImportService]
    ImportService --> Extractor[PdfTextExtractor<br/>PDFBox]
    Extractor --> Parser{StatementParser}
    Parser --> Sparkasse[SparkasseStatementParser]
    Parser --> Advanzia[AdvanziaCreditCardStatementParser]
    Sparkasse --> Check[BalanceCheck]
    Advanzia --> Check
    Check --> Fingerprint[Fingerprint<br/>skips known transactions]
    Fingerprint --> Categories[CategorisationService<br/>applies the category rules]
    Categories --> DB[(PostgreSQL<br/>Flyway migrations)]

    Client -->|GET /api/transactions| TransactionController
    Client -->|PATCH /api/transactions/id| TransactionController
    TransactionController --> TransactionService
    TransactionService -->|learns a rule| Categories
    TransactionService --> DB

    Client -->|GET /api/summary| SummaryController
    SummaryController --> SummaryService
    SummaryService --> DB
```

A new bank needs one new `StatementParser` class; the import service picks it up without changes.

## Tech stack

| Layer | Tools |
| --- | --- |
| Backend | Java 21, Spring Boot, Spring Data JPA |
| Database | PostgreSQL 17 (Docker), Flyway |
| PDF reading | Apache PDFBox |
| Tests | JUnit 5, REST Assured, Testcontainers |
| CI | GitHub Actions |

## Getting started

Requirements: Java 21, Docker Desktop.

```bash
git clone https://github.com/hetal306/home-expense-tracker.git
cd home-expense-tracker
docker compose up -d     # start PostgreSQL
./gradlew bootRun        # start the app on http://localhost:8080
```

Check that it runs:

```bash
curl http://localhost:8080/actuator/health
```

### Use the API

Upload a PDF statement:

```bash
curl -i -F "file=@my-statement.pdf;type=application/pdf" http://localhost:8080/api/imports
```

List one month's transactions (add `&accountId=1` for a single account):

```bash
curl -s "http://localhost:8080/api/transactions?month=2026-02"
```

```json
[
  {
    "id": 1,
    "accountId": 1,
    "account": "Sparkasse Giro",
    "bookingDate": "2026-02-05",
    "amount": -20.00,
    "currency": "EUR",
    "description": "Kartenzahlung Rewe Markt Musterstadt",
    "category": "Groceries"
  }
]
```

`category` is `null` until a rule matches.

Correct a category by hand:

```bash
curl -s -X PATCH -H "Content-Type: application/json" \
  -d '{"category": "Eating out"}' http://localhost:8080/api/transactions/2
```

```json
{
  "transaction": {
    "id": 2,
    "accountId": 1,
    "account": "Sparkasse Giro",
    "bookingDate": "2026-02-06",
    "amount": -4.00,
    "currency": "EUR",
    "description": "Kartenzahlung Bäckerei Muster",
    "category": "Eating out"
  },
  "learnedPattern": "BÄCKEREI MUSTER",
  "otherTransactionsCategorised": 3
}
```

`learnedPattern` is the rule text the app guessed, or `null` if it learned nothing. For a one-off, such as clothes bought
at the supermarket, send `{"category": "Shopping", "onlyThisOnce": true}`: only this transaction changes.

Get one month's summary (add `&accountId=1` for a single account):

```bash
curl -s "http://localhost:8080/api/summary?month=2026-02"
```

```json
{
  "month": "2026-02",
  "accountId": null,
  "income": 2500.00,
  "expenses": -765.00,
  "balance": 1735.00,
  "categories": [
    { "category": "Salary", "kind": "INCOME", "total": 2500.00, "transactions": 1 },
    { "category": "Rent", "kind": "EXPENSE", "total": -700.00, "transactions": 1 },
    { "category": "Groceries", "kind": "EXPENSE", "total": -50.00, "transactions": 2 },
    { "category": "Uncategorised", "kind": null, "total": -15.00, "transactions": 1 }
  ],
  "transfersLeftOut": 2
}
```

### Run the tests

```bash
./gradlew test
```

Tests start their own throwaway PostgreSQL with Testcontainers, so they don't need (or touch) the local database.

## Results

- **More than 150 automated tests,** from parser unit tests to API tests over real HTTP and a real PostgreSQL. They run
  in CI on every push.
- **Both parsers checked against real statements** on my own machine; every balance matched to the cent.

## Project structure

```
src/main/java/io/github/hetal306/home_expense_tracker/
  importing/     PDF reading, one parser per bank, balance check, POST /api/imports
  transaction/   stored transactions, duplicate detection, GET and PATCH /api/transactions
  summary/       monthly totals per category, GET /api/summary
  account/       bank accounts and credit cards
  category/      categories, category rules, applying and learning them
  web/           one error handler for the whole API
src/main/resources/db/migration/   Flyway migrations
src/test/java/                     unit, repository and API tests
compose.yaml                       local PostgreSQL
```

## Roadmap

- [x] Phase 0: Project setup, database, CI
- [x] Phase 1: Import bank and credit card statements (PDF)
- [x] Phase 2: Automatic categorisation
- [ ] Phase 3: Receipt scanning, item by item
- [ ] Phase 4: Product matching and price history
- [ ] Phase 5: Cheapest-shop comparison and offer detection
- [ ] Phase 6: React dashboard
- [ ] Phase 7: End-to-end tests and demo data

## Privacy

Real statements and receipts never belong in this repository. They stay in a git-ignored `private-data/` folder, and
tests generate their own PDFs from made-up data.

## License

[MIT](LICENSE)

## Contact

Hetal Thakkar · [LinkedIn](https://linkedin.com/in/hetal-thakkar3006) · [GitHub](https://github.com/hetal306)
