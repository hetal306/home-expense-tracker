package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One transaction line as read from a statement, before it is saved.
 * Amount in our sign: negative = money out.
 */
public record ParsedTransaction(LocalDate bookingDate, BigDecimal amount, String description) {
}