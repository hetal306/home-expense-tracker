package io.github.hetal306.home_expense_tracker.category;

/**
 * Must match the CHECK constraint in V2: kind IN ('EXPENSE', 'INCOME', 'TRANSFER').
 */
public enum CategoryKind {
    EXPENSE,
    INCOME,
    TRANSFER    // between our own accounts: left out of the monthly summary, or it would count twice
}
