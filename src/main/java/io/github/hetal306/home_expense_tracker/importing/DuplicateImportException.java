package io.github.hetal306.home_expense_tracker.importing;

/**
 * The exact same file (same bytes, same SHA-256 hash) was imported before.
 * The error handler turns it into 409 Conflict.
 */
public class DuplicateImportException extends RuntimeException {

    public DuplicateImportException(String message) {
        super(message);
    }
}
