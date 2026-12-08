package io.github.hetal306.home_expense_tracker.account;

/**
 * The kinds of account we support.
 * Must match the CHECK constraint in V1: type IN ('CHECKING', 'CREDIT_CARD').
 */
public enum AccountType {
    CHECKING,      // Girokonto, e.g. Sparkasse
    CREDIT_CARD
}