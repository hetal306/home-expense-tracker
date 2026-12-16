package io.github.hetal306.home_expense_tracker.web;

import io.github.hetal306.home_expense_tracker.account.AccountNotFoundException;
import io.github.hetal306.home_expense_tracker.category.UnknownCategoryException;
import io.github.hetal306.home_expense_tracker.importing.BalanceMismatchException;
import io.github.hetal306.home_expense_tracker.importing.DuplicateImportException;
import io.github.hetal306.home_expense_tracker.importing.PdfReadException;
import io.github.hetal306.home_expense_tracker.importing.StatementParseException;
import io.github.hetal306.home_expense_tracker.importing.UnsupportedStatementException;
import io.github.hetal306.home_expense_tracker.transaction.TransactionNotFoundException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

/**
 * Turns exceptions from all controllers into Problem Details (RFC 9457, application/problem+json):
 * <pre>
 * { "type": "about:blank", "title": "Already imported", "status": 409,
 *   "detail": "This exact file was already imported.", "instance": "/api/imports" }
 * </pre>
 * Also covers Spring's own errors: missing "file" part or "month" parameter (400),
 * "month=2026-13" (400), file too large (413).
 * <p>
 * Keep only ONE such class in the app: two would both claim Spring's errors.
 * That's why it lives in the shared "web" package, not in a feature.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    // ---- uploads (POST /api/imports) ----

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

    // 422: the layout was recognised, but a required line (period, balance) is missing.
    // Usually means the bank changed its PDF layout.
    @ExceptionHandler(StatementParseException.class)
    ProblemDetail parseFailed(StatementParseException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Statement could not be read", e.getMessage());
    }

    // 422: opening balance + transactions != closing balance, so a line was missed or misread.
    @ExceptionHandler(BalanceMismatchException.class)
    ProblemDetail balanceMismatch(BalanceMismatchException e) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "Balance check failed", e.getMessage());
        // Extra field in the JSON, so a client (or test) can read the difference as a number.
        problem.setProperty("difference", e.getDifference());
        return problem;
    }

    // ---- transactions (GET and PATCH /api/transactions) ----

    // 404 Not Found: the account id in the request doesn't exist.
    @ExceptionHandler(AccountNotFoundException.class)
    ProblemDetail accountNotFound(AccountNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Account not found", e.getMessage());
    }

    // 404: the transaction id in the URL doesn't exist.
    @ExceptionHandler(TransactionNotFoundException.class)
    ProblemDetail transactionNotFound(TransactionNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Transaction not found", e.getMessage());
    }

    // 422: the URL and the JSON are fine, but there is no category with this name.
    @ExceptionHandler(UnknownCategoryException.class)
    ProblemDetail unknownCategory(UnknownCategoryException e) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Unknown category", e.getMessage());
    }

    // 400: a field in the JSON body is missing. Spring's own detail ("Invalid request content.")
    // doesn't say which one.
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        e.getBody().setDetail(e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; ")));
        return super.handleMethodArgumentNotValid(e, headers, status, request);
    }

    /**
     * Builds the error body: status, a short title (same for every error of this kind)
     * and the detail (the exception's message, specific to this request).
     */
    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
