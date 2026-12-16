package io.github.hetal306.home_expense_tracker.transaction;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/**
 * Lists stored transactions and corrects their category.
 * <pre>
 * curl -i "http://localhost:8080/api/transactions?month=2026-02"
 * curl -i "http://localhost:8080/api/transactions?month=2026-02&amp;accountId=1"
 * curl -i -X PATCH -H "Content-Type: application/json" -d '{"category": "Eating out"}' \
 *      http://localhost:8080/api/transactions/7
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

    /**
     * PATCH /api/transactions/{id} with {"category": "Eating out"} -> 200 + the corrected transaction
     * and the rule learned from it (none with "onlyThisOnce": true). Missing category -> 400, unknown id -> 404, unknown category -> 422.
     */
    @PatchMapping("/{id}")
    public ChangeCategoryResult changeCategory(@PathVariable Long id,
                                               @Valid @RequestBody ChangeCategoryRequest request) {
        return transactionService.changeCategory(id, request.category(), request.learnRule());
    }
}
