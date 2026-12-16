package io.github.hetal306.home_expense_tracker.transaction;

/**
 * What PATCH /api/transactions/{id} sends back, e.g.
 * {"transaction": {...}, "learnedPattern": "BÄCKEREI MUSTER", "otherTransactionsCategorised": 3}
 *
 * @param learnedPattern               the rule text the app guessed, so a bad guess is visible at once;
 *                                     null = no rule was created or changed
 * @param otherTransactionsCategorised stored transactions without a category that got one now
 */
public record ChangeCategoryResult(
        TransactionResponse transaction,
        String learnedPattern,
        int otherTransactionsCategorised) {
}
