package io.github.hetal306.home_expense_tracker.importing;

/**
 * The uploaded file could not be read as a text PDF (empty, not a PDF, password, scan).
 * The error handler turns it into 400 Bad Request.
 */
public class PdfReadException extends RuntimeException {

    public PdfReadException(String message) {
        super(message);
    }

    public PdfReadException(String message, Throwable cause) {
        super(message, cause);
    }
}