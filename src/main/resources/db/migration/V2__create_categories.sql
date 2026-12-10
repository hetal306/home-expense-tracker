-- =====================================================================
-- V2: spending categories, and a category per transaction.
-- Never edit this file once it has been applied: add V3__... instead.
-- =====================================================================

CREATE TABLE categories
(
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    name VARCHAR(50) NOT NULL UNIQUE,

    -- EXPENSE and INCOME count in the monthly summary.
    -- TRANSFER = money moving between our own accounts (e.g. the Giro paying the credit card bill):
    -- it appears on both accounts, so the summary must leave it out or it would count twice.
    kind VARCHAR(20) NOT NULL CHECK (kind IN ('EXPENSE', 'INCOME', 'TRANSFER'))
);

-- Default categories. More can be added later through the app.
INSERT INTO categories (name, kind)
VALUES ('Groceries', 'EXPENSE'),
       ('Rent', 'EXPENSE'),
       ('Utilities', 'EXPENSE'),          -- electricity, gas, water, Rundfunkbeitrag
       ('Insurance', 'EXPENSE'),
       ('Transport', 'EXPENSE'),          -- fuel, Deutschlandticket, train, taxi
       ('Eating out', 'EXPENSE'),
       ('Shopping', 'EXPENSE'),           -- clothes, household items, online shops
       ('Health', 'EXPENSE'),             -- pharmacy, doctor
       ('Phone & Internet', 'EXPENSE'),
       ('Subscriptions', 'EXPENSE'),      -- streaming, memberships
       ('Bank fees', 'EXPENSE'),          -- e.g. Sparkasse Entgeltabrechnung
       ('Cash withdrawal', 'EXPENSE'),
       ('Other expenses', 'EXPENSE'),
       ('Salary', 'INCOME'),
       ('Other income', 'INCOME'),        -- refunds from friends, tax refund
       ('Own transfer', 'TRANSFER');      -- credit card payment, moving money between own accounts

-- NULL = not categorised yet. Every imported transaction starts like this;
-- the rule engine (Phase 2) and manual fixes fill it in.
ALTER TABLE transactions
    ADD COLUMN category_id BIGINT REFERENCES categories (id);

-- For the monthly summary per category.
CREATE INDEX idx_transactions_category ON transactions (category_id);
