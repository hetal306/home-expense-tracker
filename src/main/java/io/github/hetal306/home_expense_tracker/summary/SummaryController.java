package io.github.hetal306.home_expense_tracker.summary;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/**
 * Monthly totals per category.
 * <pre>
 * curl -i "http://localhost:8080/api/summary?month=2026-02"
 * curl -i "http://localhost:8080/api/summary?month=2026-02&amp;accountId=1"
 * </pre>
 */
@RestController
@RequestMapping("/api/summary")
public class SummaryController {

    private final SummaryService summaryService;

    public SummaryController(SummaryService summaryService) {
        this.summaryService = summaryService;
    }

    /**
     * GET /api/summary?month=YYYY-MM[&amp;accountId=N] -> 200 + MonthlySummary (zeros for an empty month).
     * Same parameters and errors as GET /api/transactions: bad month 400, unknown accountId 404.
     */
    @GetMapping
    public MonthlySummary summary(@RequestParam YearMonth month,
                                  @RequestParam(required = false) Long accountId) {
        return summaryService.summarise(month, accountId);
    }
}
