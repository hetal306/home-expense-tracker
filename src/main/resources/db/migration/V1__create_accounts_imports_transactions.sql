-- =====================================================================
-- V1: first tables for statement import.
-- Flyway runs this ONCE per database and records it in flyway_schema_history.
-- Never edit this file after it has been applied: add V2__... instead.
-- =====================================================================

-- ---------------------------------------------------------------------
-- accounts: one row per bank account or credit card
-- ---------------------------------------------------------------------
CREATE TABLE accounts
(
    -- Auto-numbered primary key. Same idea as IDENTITY(1,1) in SQL Server.
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Friendly name shown in the app, e.g. 'Sparkasse Giro'. No two accounts share a name.
    name       VARCHAR(100) NOT NULL UNIQUE,

    -- The database itself rejects any value not in this list.
    type       VARCHAR(20)  NOT NULL CHECK (type IN ('CHECKING', 'CREDIT_CARD')),

    bank       VARCHAR(100) NOT NULL,

    -- ISO currency code: EUR, INR, ...
    currency   VARCHAR(3)   NOT NULL DEFAULT 'EUR',

    -- TIMESTAMPTZ = timestamp with time zone (like DATETIMEOFFSET in SQL Server).
    -- now() fills it automatically on insert.
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- imports: one row per uploaded PDF statement
-- ---------------------------------------------------------------------
CREATE TABLE imports
(
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Which account this statement belongs to. REFERENCES = foreign key:
    -- you can't point at an account that doesn't exist.
    account_id      BIGINT       NOT NULL REFERENCES accounts (id),

    file_name       VARCHAR(255) NOT NULL,

    -- SHA-256 of the file's bytes, written as 64 hex characters.
    -- UNIQUE means the exact same PDF can never be imported twice.
    file_hash       VARCHAR(64)  NOT NULL UNIQUE,

    -- Filled in after parsing. NULL while pending, or if the PDF doesn't print them
    -- (a credit card bill may have no opening balance, for example).
    period_start    DATE,
    period_end      DATE,

    -- NUMERIC(12,2) = exact decimal, up to 10 digits before the comma and 2 after.
    -- Never use FLOAT/DOUBLE for money: 0.1 + 0.2 is not exactly 0.3 in floating point.
    opening_balance NUMERIC(12, 2),
    closing_balance NUMERIC(12, 2),

    -- Lifecycle of an import: starts PENDING, ends COMPLETED or FAILED.
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),

    -- Why it failed, e.g. 'balance check failed: off by 23.45'
    error_message   TEXT,

    imported_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- A period can't end before it starts. (If either date is NULL, the check passes.)
    CHECK (period_end >= period_start)
);

-- ---------------------------------------------------------------------
-- transactions: one row per line on a statement
-- ---------------------------------------------------------------------
CREATE TABLE transactions
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    account_id   BIGINT         NOT NULL REFERENCES accounts (id),

    -- Which PDF this line came from, so one bad import can be traced or undone.
    import_id    BIGINT         NOT NULL REFERENCES imports (id),

    booking_date DATE           NOT NULL,

    -- Convention: negative = money out, positive = money in.
    amount       NUMERIC(12, 2) NOT NULL,

    currency     VARCHAR(3)     NOT NULL DEFAULT 'EUR',

    -- The text from the statement, e.g. 'REWE MARKT GMBH SAGT DANKE'.
    -- TEXT = no length limit (like VARCHAR(MAX) in SQL Server).
    description  TEXT           NOT NULL,

    -- SHA-256 of (date + amount + description), calculated by our Java code.
    -- Used to spot the same transaction arriving in two different PDFs.
    fingerprint  VARCHAR(64)    NOT NULL,

    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),

    -- The same fingerprint may appear only once per account.
    -- Giving the constraint a name makes the error message readable.
    CONSTRAINT uq_transactions_account_fingerprint UNIQUE (account_id, fingerprint)
);

-- Speeds up "show me December for account X", which GET /api/transactions will do constantly.
CREATE INDEX idx_transactions_account_date ON transactions (account_id, booking_date);