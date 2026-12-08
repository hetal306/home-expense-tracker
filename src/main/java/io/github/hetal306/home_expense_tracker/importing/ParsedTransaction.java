package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One transaction line as read from a statement, before it is saved.
 * <p>
 * A "record" (Java 16+) is a short way to write an immutable data class:
 * Java generates the constructor, getters (bookingDate(), amount(), ...),
 * equals(), hashCode() and toString() for you.
 */
public record ParsedTransaction(LocalDate bookingDate, BigDecimal amount, String description) {
}