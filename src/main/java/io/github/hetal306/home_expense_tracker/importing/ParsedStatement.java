package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything a parser read from one statement.
 * Balances may be null: a credit card bill may not print an opening balance.
 */
public record ParsedStatement(
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal openingBalance,
        BigDecimal closingBalance,
        List<ParsedTransaction> transactions) {
}