-- =====================================================================
-- V3: categorisation rules, e.g. "description contains REWE -> Groceries".
-- Never edit this file once it has been applied: add V4__... instead.
-- =====================================================================

CREATE TABLE category_rules
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    -- Matched as "contains", ignoring case and extra spaces. Stored normalised by the Java code
    -- (upper case, single spaces), so "rewe" and "REWE" are the same rule.
    pattern     VARCHAR(100) NOT NULL CHECK (char_length(pattern) >= 2),

    category_id BIGINT       NOT NULL REFERENCES categories (id),

    -- NULL = the rule applies to every account. Set = only this account, and it wins over
    -- general rules (e.g. "EINZAHLUNG" on the credit card = Own transfer).
    account_id  BIGINT REFERENCES accounts (id),

    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- One rule per pattern and account. NULLS NOT DISTINCT: without it, PostgreSQL treats every
    -- NULL account as different, so two general "REWE" rules would both be allowed.
    CONSTRAINT uq_category_rules_pattern_account UNIQUE NULLS NOT DISTINCT (pattern, account_id)
);

-- Default rules: public supermarket chain names and a Sparkasse booking type.
-- Rules for one account can't be inserted here: accounts are created on the first upload.
INSERT INTO category_rules (pattern, category_id)
SELECT rule.pattern, categories.id
FROM (VALUES ('REWE', 'Groceries'),
             ('EDEKA', 'Groceries'),
             ('LIDL', 'Groceries'),
             ('ALDI', 'Groceries'),
             ('KAUFLAND', 'Groceries'),
             ('NETTO', 'Groceries'),
             ('PENNY', 'Groceries'),
             ('ENTGELTABRECHNUNG', 'Bank fees')) AS rule (pattern, category)
         JOIN categories ON categories.name = rule.category;
