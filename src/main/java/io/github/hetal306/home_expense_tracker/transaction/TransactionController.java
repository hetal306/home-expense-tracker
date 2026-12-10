package io.github.hetal306.home_expense_tracker.transaction;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/**
 * List endpoint for stored transactions.
 * <pre>
 * curl -i "http://localhost:8080/api/transactions?month=2026-02"
 * curl -i "http://localhost:8080/api/transactions?month=2026-02&amp;accountId=1"
 * </pre>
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
     * Missing or invalid month ("2026-13", "february") or non-numeric accountId -> 400.
     * No accountId = all accounts; unknown accountId -> 404.
     */
    @GetMapping
    public List<TransactionResponse> list(@RequestParam YearMonth month,
                                          @RequestParam(required = false) Long accountId) {
        return transactionService.findByMonth(month, accountId);
    }
}
