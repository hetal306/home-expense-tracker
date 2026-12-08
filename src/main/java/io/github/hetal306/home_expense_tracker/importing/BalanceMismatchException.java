package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;

/**
 * The statement's numbers don't add up: a line was probably missed or misread.
 */
public class BalanceMismatchException extends RuntimeException {

    private final BigDecimal difference;

    public BalanceMismatchException(String message, BigDecimal difference) {
        super(message);
        this.difference = difference;
    }

    /**
     * Printed closing balance minus calculated closing balance.
     */
    public BigDecimal getDifference() {
        return difference;
    }
}