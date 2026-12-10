package io.github.hetal306.home_expense_tracker.transaction;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    // For GET /api/transactions. Same date: ordered by id (= stored order), so lines of one day always
    // come back in the same order. @EntityGraph loads the account in the same query, because every
    // response row shows the account name (otherwise: one extra query per account, "N+1").
    @EntityGraph(attributePaths = "account")
    List<Transaction> findByAccountIdAndBookingDateBetweenOrderByBookingDateAscIdAsc(
            Long accountId, LocalDate from, LocalDate to);

    // Same, for all accounts.
    @EntityGraph(attributePaths = "account")
    List<Transaction> findByBookingDateBetweenOrderByBookingDateAscIdAsc(LocalDate from, LocalDate to);

    // For the import: "have we already stored this line for this account?"
    boolean existsByAccountIdAndFingerprint(Long accountId, String fingerprint);
}
