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

## Run the tests

```bash
./gradlew test
```

Tests start their own throwaway PostgreSQL with Testcontainers, so they don't need (or touch) the local database.

## Roadmap

- [x] Phase 0 — Project setup, database, CI
- [ ] Phase 1 — Import bank & credit card statements (CSV, PDF)
- [ ] Phase 2 — Automatic categorisation
- [ ] Phase 3 — Receipt scanning (item-level data)
- [ ] Phase 4 — Product matching & price history
- [ ] Phase 5 — Cheapest-shop comparison & offer detection
- [ ] Phase 6 — React dashboard
- [ ] Phase 7 — End-to-end tests & demo data

## Privacy

Real statements and receipts are never committed. They live in an ignored
`private-data/` folder; the repo only contains made-up sample data.