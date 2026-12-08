package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.importing.BalanceCheck;
import io.github.hetal306.home_expense_tracker.importing.BalanceMismatchException;
import io.github.hetal306.home_expense_tracker.importing.ParsedStatement;
import io.github.hetal306.home_expense_tracker.importing.ParsedTransaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Plain unit tests: no Spring, no database, no PDF.
 */
class BalanceCheckTest {

    /**
     * Builds a statement from opening, closing and a list of amounts. null = balance not printed.
     */
    private static ParsedStatement statement(String opening, String closing, String... amounts) {
        List<ParsedTransaction> transactions = Arrays.stream(amounts)
                .map(amount -> new ParsedTransaction(
                        LocalDate.of(2026, 11, 5), new BigDecimal(amount), "TEST"))
                .toList();
        return new ParsedStatement(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                opening == null ? null : new BigDecimal(opening),
                closing == null ? null : new BigDecimal(closing),
                transactions);
    }

    @Test
    void passesWhenTheNumbersAddUp() {
        // 1000.00 - 23.45 - 100.00 + 2500.00 = 3376.55
        assertThat(BalanceCheck.verify(statement("1000.00", "3376.55", "-23.45", "-100.00", "2500.00")))
                .isEqualTo(BalanceCheck.Outcome.PASSED);
    }

    @Test
    void passesForAMonthWithNoTransactions() {
        assertThat(BalanceCheck.verify(statement("1000.00", "1000.00")))
                .isEqualTo(BalanceCheck.Outcome.PASSED);
    }

    @Test
    void failsWhenALineIsMissing() {
        // The real statement had a -6.55 coffee that the "parser" missed: 1000 - 23.45 - 100 - 6.55 = 870.00
        assertThatThrownBy(() -> BalanceCheck.verify(statement("1000.00", "870.00", "-23.45", "-100.00")))
                .isInstanceOf(BalanceMismatchException.class)
                .hasMessageContaining("difference -6.55");
    }

    @Test
    void failsOnASingleCent() {
        // Boundary value: the smallest possible difference must still fail. No tolerance with money.
        assertThatThrownBy(() -> BalanceCheck.verify(statement("1000.00", "876.54", "-123.45")))
                .isInstanceOf(BalanceMismatchException.class)
                .hasMessageContaining("difference -0.01");
    }

    @Test
    void sameAmountWithDifferentDecimalsCountsAsEqual() {
        // 1000.00 - 123.50 = 876.50, and the statement prints "876.5": same amount.
        assertThat(BalanceCheck.verify(statement("1000.00", "876.5", "-123.50")))
                .isEqualTo(BalanceCheck.Outcome.PASSED);
    }

    @Test
    void skippedWhenOpeningBalanceIsNotPrinted() {
        assertThat(BalanceCheck.verify(statement(null, "876.55", "-123.45")))
                .isEqualTo(BalanceCheck.Outcome.SKIPPED_NO_BALANCES);
    }
}