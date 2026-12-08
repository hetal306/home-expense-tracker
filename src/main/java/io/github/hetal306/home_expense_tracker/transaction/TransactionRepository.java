package io.github.hetal306.home_expense_tracker.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    // "AccountId" = the id field INSIDE the account field (account.id), i.e. the account_id column.
    // "Between" is INCLUSIVE on both ends: from <= booking_date <= to.
    List<Transaction> findByAccountIdAndBookingDateBetweenOrderByBookingDateAsc(
            Long accountId, LocalDate from, LocalDate to);

    // For the import step later: "have we already stored this line for this account?"
    boolean existsByAccountIdAndFingerprint(Long accountId, String fingerprint);
}