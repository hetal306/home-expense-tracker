package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What POST /api/imports sends back after a successful upload.
 * <p>
 * Spring turns this record into JSON automatically (with Jackson): every component becomes a field,
 * e.g. {"importId": 1, "account": "Sparkasse Giro", "periodStart": "2026-02-01", ...}.
 * We return this small record instead of the StatementImport entity on purpose:
 * the API shape stays stable even if the table changes, and no lazy relation can blow up
 * while JSON is being written.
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
        BalanceCheck.Outcome balanceCheck) {
}
