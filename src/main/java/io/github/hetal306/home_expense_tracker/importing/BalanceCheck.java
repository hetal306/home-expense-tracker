package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;

/**
 * Verifies: opening balance + sum of transactions = closing balance.
 * The bank's own numbers act as an independent check on our parser.
 */
public final class BalanceCheck {

    public enum Outcome {
        PASSED,               // the numbers add up
        SKIPPED_NO_BALANCES   // the statement didn't print both balances, so nothing to check
    }

    private BalanceCheck() {
    }

    /**
     * @throws BalanceMismatchException if the numbers don't add up (even by one cent)
     */
    public static Outcome verify(ParsedStatement statement) {
        BigDecimal opening = statement.openingBalance();
        BigDecimal closing = statement.closingBalance();

        if (opening == null || closing == null) {
            return Outcome.SKIPPED_NO_BALANCES;
        }

        // Add up all amounts. reduce = start at ZERO, then add each amount in turn.
        BigDecimal total = statement.transactions().stream()
                .map(ParsedTransaction::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal expectedClosing = opening.add(total);

        // compareTo, NOT equals: 876.5 and 876.50 are the same amount,
        // but BigDecimal.equals() also compares the scale (see Step 1.3).
        if (expectedClosing.compareTo(closing) != 0) {
            BigDecimal difference = closing.subtract(expectedClosing);
            throw new BalanceMismatchException(String.format(
                    "Balance check failed: opening %s + transactions %s = %s, "
                            + "but the statement says %s (difference %s). "
                            + "A line was probably missed or misread.",
                    opening, total, expectedClosing, closing, difference), difference);
        }
        return Outcome.PASSED;
    }
}