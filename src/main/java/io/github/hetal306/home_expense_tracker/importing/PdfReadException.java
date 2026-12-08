package io.github.hetal306.home_expense_tracker.importing;

/**
 * The uploaded file could not be read as a text PDF.
 * RuntimeException = "unchecked": callers aren't forced to write try/catch everywhere.
 * Later, the upload endpoint will turn it into a clear 400 Bad Request.
 */
public class PdfReadException extends RuntimeException {

    public PdfReadException(String message) {
        super(message);
    }

    public PdfReadException(String message, Throwable cause) {
        super(message, cause);
    }
}