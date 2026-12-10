package io.github.hetal306.home_expense_tracker.transaction;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    // "AccountId" = the id field INSIDE the account field (account.id), i.e. the account_id column.
    // "Between" is INCLUSIVE on both ends: from <= booking_date <= to.
    // "OrderByBookingDateAscIdAsc": by date, and on the same date by id (= the order they were stored),
    // so two lines on one day always come back in the same order.
    // @EntityGraph(attributePaths = "account"): load the Account in the SAME query (a JOIN).
    // Without it, reading transaction.getAccount().getName() for 100 rows would fire 100 extra
    // queries (the "N+1 problem"), because the relation is LAZY.
    @EntityGraph(attributePaths = "account")
    List<Transaction> findByAccountIdAndBookingDateBetweenOrderByBookingDateAscIdAsc(
            Long accountId, LocalDate from, LocalDate to);

    // Same, for all accounts.
    @EntityGraph(attributePaths = "account")
    List<Transaction> findByBookingDateBetweenOrderByBookingDateAscIdAsc(LocalDate from, LocalDate to);

    // For the import: "have we already stored this line for this account?"
    boolean existsByAccountIdAndFingerprint(Long accountId, String fingerprint);
}
