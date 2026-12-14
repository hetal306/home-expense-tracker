package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What POST /api/imports sends back after a successful upload, e.g.
 * {"importId": 1, "account": "Sparkasse Giro", "periodStart": "2026-02-01", ...}.
 * A separate record, not the StatementImport entity, so the API shape doesn't follow table changes.
 */
public record ImportResult(
        Long importId,
        Long accountId,
        String account,
        String fileName,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal openingBalance,
        BigDecimal closingBalance,
        int transactionsImported,   // new rows saved
        int duplicatesSkipped,      // already stored from an earlier statement of the same account
        int transactionsCategorised,        // of the new rows: a category rule matched
        int olderTransactionsCategorised,   // stored earlier without a category, a rule matches now
        BalanceCheck.Outcome balanceCheck) {
}
