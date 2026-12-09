package io.github.hetal306.home_expense_tracker.importing;

/**
 * Thrown when a PDF looks like a statement we know (supports() said yes),
 * but a required part is missing, e.g. no closing balance.
 * In practice this usually means the bank changed its PDF layout.
 */
public class StatementParseException extends RuntimeException {

    public StatementParseException(String message) {
        super(message);
    }
}