package io.github.hetal306.home_expense_tracker.importing;

/**
 * Lifecycle of one uploaded PDF.
 * Must match the CHECK constraint in V1: status IN ('PENDING', 'COMPLETED', 'FAILED').
 */
public enum ImportStatus {
    PENDING,    // uploaded, not parsed yet
    COMPLETED,  // parsed, balances checked, transactions saved
    FAILED      // something went wrong; see errorMessage
}