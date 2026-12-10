package io.github.hetal306.home_expense_tracker.importing;

/**
 * The PDF is readable, but no parser recognises its layout
 * (another bank, the Sparkasse print view, a random PDF...).
 * The error handler turns it into 422 Unprocessable Content.
 */
public class UnsupportedStatementException extends RuntimeException {

    public UnsupportedStatementException(String message) {
        super(message);
    }
}
