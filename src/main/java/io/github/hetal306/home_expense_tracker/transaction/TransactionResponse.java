package io.github.hetal306.home_expense_tracker.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One transaction as GET /api/transactions returns it, e.g.
 * {"id": 7, "accountId": 1, "account": "Sparkasse Giro", "bookingDate": "2026-02-05",
 *  "amount": -4.00, "currency": "EUR", "description": "Kartenzahlung Bäckerei Muster",
 *  "category": "Eating out"}
 * <p>
 * Not the entity: only these fields leave the server (no fingerprint, no import internals).
 */
public record TransactionResponse(
        Long id,
        Long accountId,
        String account,
        LocalDate bookingDate,
        BigDecimal amount,       // negative = money out
        String currency,
        String description,
        String category) {       // null = not categorised yet

    /**
     * Entity -> response. Needs account and category loaded (the repository's @EntityGraph does that).
     */
    static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getAccount().getName(),
                transaction.getBookingDate(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getDescription(),
                transaction.getCategory() == null ? null : transaction.getCategory().getName());
    }
}
