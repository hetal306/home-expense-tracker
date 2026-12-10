# Home Expense Tracker

![CI](https://github.com/hetal306/home-expense-tracker/actions/workflows/ci.yml/badge.svg)

A household expense tracker that imports bank and credit card statements, reads grocery receipts item by item, finds the
cheapest shop for each product, and asks whether an unusually low price was a special offer.

> 🚧 Work in progress — built step by step. See the roadmap below.

## Tech stack

| Layer | Tools |
| --- | --- |
| Backend | Java 21, Spring Boot, Spring Data JPA |
| Database | PostgreSQL 17 (Docker), Flyway |
| PDF reading | Apache PDFBox |
| Tests | JUnit 5, REST Assured, Testcontainers |
| CI | GitHub Actions |

## Run it locally

Requirements: Java 21, Docker Desktop.

```bash
docker compose up -d     # start PostgreSQL
./gradlew bootRun        # start the app on http://localhost:8080
```

Health check:

```bash
curl http://localhost:8080/actuator/health
```

## Use the API

Upload a PDF statement (supported: Sparkasse Kontoauszug, Advanzia credit card bill):

```bash
curl -i -F "file=@my-statement.pdf;type=application/pdf" http://localhost:8080/api/imports
```

The import is checked before anything is saved: opening balance + all transactions must equal the
closing balance, the same file can't be imported twice, and transactions already stored are skipped.
Errors come back as [Problem Details](https://www.rfc-editor.org/rfc/rfc9457) (400 unreadable file,
409 already imported, 422 unknown layout or balance mismatch).

List one month's transactions (all accounts, or one with `accountId`):

```bash
curl -s "http://localhost:8080/api/transactions?month=2026-02"
```

## Run the tests

```bash
./gradlew test
```

Tests start their own throwaway PostgreSQL with Testcontainers, so they don't need (or touch) the local database.

## Roadmap

- [x] Phase 0 — Project setup, database, CI
- [x] Phase 1 — Import bank & credit card statements (PDF)
- [ ] Phase 2 — Automatic categorisation
- [ ] Phase 3 — Receipt scanning (item-level data)
- [ ] Phase 4 — Product matching & price history
- [ ] Phase 5 — Cheapest-shop comparison & offer detection
- [ ] Phase 6 — React dashboard
- [ ] Phase 7 — End-to-end tests & demo data

## Privacy

Real statements and receipts are never committed. They live in an ignored
`private-data/` folder; the repo only contains made-up sample data.