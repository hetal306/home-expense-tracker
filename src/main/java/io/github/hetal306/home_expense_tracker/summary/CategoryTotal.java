package io.github.hetal306.home_expense_tracker.summary;

import io.github.hetal306.home_expense_tracker.category.CategoryKind;

import java.math.BigDecimal;

/**
 * One line of the monthly summary, e.g. {"category": "Groceries", "kind": "EXPENSE", "total": -120.00,
 * "transactions": 6}.
 *
 * @param kind  null for the "Uncategorised" line
 * @param total sum of the amounts, negative = money out; refunds are included (they lower it)
 */
public record CategoryTotal(
        String category,
        CategoryKind kind,
        BigDecimal total,
        int transactions) {
}
