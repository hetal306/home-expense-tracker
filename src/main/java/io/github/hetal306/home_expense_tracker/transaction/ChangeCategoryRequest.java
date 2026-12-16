package io.github.hetal306.home_expense_tracker.transaction;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of PATCH /api/transactions/{id}: {"category": "Eating out"} or
 * {"category": "Shopping", "onlyThisOnce": true}.
 *
 * @param onlyThisOnce true = change only this transaction and learn no rule (e.g. one clothes purchase
 *                     at the supermarket); missing or null = false
 */
public record ChangeCategoryRequest(
        @NotBlank(message = "is required, e.g. \"Groceries\"") String category,
        Boolean onlyThisOnce) {

    boolean learnRule() {
        return !Boolean.TRUE.equals(onlyThisOnce);
    }
}
