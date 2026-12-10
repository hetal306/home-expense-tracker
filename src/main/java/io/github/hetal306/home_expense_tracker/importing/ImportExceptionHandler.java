package io.github.hetal306.home_expense_tracker.importing;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns our exceptions into clear HTTP error responses.
 * <p>
 * Without this, every exception would become a generic 500 Internal Server Error.
 * Each error body is a "Problem Detail" (standard RFC 9457, content type application/problem+json):
 * <pre>
 * { "type": "about:blank", "title": "Already imported", "status": 409,
 *   "detail": "This exact file was already imported.", "instance": "/api/imports" }
 * </pre>
 * {@code @RestControllerAdvice}: Spring calls these methods when a controller throws.
 * Extending {@code ResponseEntityExceptionHandler} gives Problem Details for Spring's OWN errors too,
 * e.g. missing "file" part (400) or file too large (413).
 */
@RestControllerAdvice
public class ImportExceptionHandler extends ResponseEntityExceptionHandler {

    // 400 Bad Request: the file itself is wrong (empty, not a PDF, scan, password).
    @ExceptionHandler(PdfReadException.class)
    ProblemDetail unreadableFile(PdfReadException e) {
        return problem(HttpStatus.BAD_REQUEST, "Unreadable file", e.getMessage());
    }

    // 409 Conflict: the request is fine, but clashes with what is already stored.
    @ExceptionHandler(DuplicateImportException.class)
    ProblemDetail alreadyImported(DuplicateImportException e) {
        return problem(HttpStatus.CONFLICT, "Already imported", e.getMessage());
    }

    // 422 Unprocessable Content: a valid PDF, but its content can't be imported.
    @ExceptionHandler(UnsupportedStatementException.class)
    ProblemDetail unknownLayout(UnsupportedStatementException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Unknown statement layout", e.getMessage());
    }

    @ExceptionHandler(StatementParseException.class)
    ProblemDetail parseFailed(StatementParseException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Statement could not be read", e.getMessage());
    }

    @ExceptionHandler(BalanceMismatchException.class)
    ProblemDetail balanceMismatch(BalanceMismatchException e) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "Balance check failed", e.getMessage());
        // Extra field in the JSON, so a client (or test) can read the difference as a number.
        problem.setProperty("difference", e.getDifference());
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
