package io.github.hetal306.home_expense_tracker.transaction;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/**
 * Manual equivalent:
 * <pre>
 * curl -i "http://localhost:8080/api/transactions?month=2026-02"
 * curl -i "http://localhost:8080/api/transactions?month=2026-02&amp;accountId=1"
 * </pre>
 * (Quotes around the URL: without them the shell treats &amp; as "run in background".)
 * Or simply open the first URL in a browser: a GET request is what a browser sends.
 */
@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * GET /api/transactions?month=YYYY-MM[&amp;accountId=N] -> 200 + JSON array (maybe empty).
     * <p>
     * Spring converts the query parameters for us:
     * <ul>
     *   <li>"2026-02" -> YearMonth. Missing, "2026-13" or "february" -> 400 (handled by Spring,
     *       turned into a Problem Detail by ApiExceptionHandler).</li>
     *   <li>"1" -> Long. "abc" -> 400. required = false: absent = null = all accounts.</li>
     * </ul>
     */
    @GetMapping
    public List<TransactionResponse> list(@RequestParam YearMonth month,
                                          @RequestParam(required = false) Long accountId) {
        return transactionService.findByMonth(month, accountId);
    }
}
