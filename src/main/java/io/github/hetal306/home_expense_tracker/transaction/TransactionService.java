package io.github.hetal306.home_expense_tracker.transaction;

import io.github.hetal306.home_expense_tracker.account.AccountNotFoundException;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Reads stored transactions for the API.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
    }

    /**
     * All transactions booked in the given month, oldest first.
     *
     * @param accountId only this account; null = all accounts
     * @throws AccountNotFoundException if accountId is given but doesn't exist
     */
    // readOnly = true: tells Hibernate nothing will be changed, so it can skip dirty checking.
    // The transaction also keeps the session open while we turn entities into records.
    @Transactional(readOnly = true)
    public List<TransactionResponse> findByMonth(YearMonth month, Long accountId) {
        // YearMonth 2026-02 -> 2026-02-01 .. 2026-02-28 (2028-02 would end on the 29th: leap year).
        // Both ends are INCLUDED by "Between", so the last day must be the real last day, not the 1st
        // of the next month (that would pull in next month's first day: a classic off-by-one).
        LocalDate first = month.atDay(1);
        LocalDate last = month.atEndOfMonth();

        List<Transaction> transactions;
        if (accountId == null) {
            transactions = transactionRepository.findByBookingDateBetweenOrderByBookingDateAscIdAsc(first, last);
        } else {
            // An unknown id would just give an empty list, which looks like "no spending this month".
            // A 404 tells the caller the id itself is wrong (typo, deleted account...).
            if (!accountRepository.existsById(accountId)) {
                throw new AccountNotFoundException(accountId);
            }
            transactions = transactionRepository
                    .findByAccountIdAndBookingDateBetweenOrderByBookingDateAscIdAsc(accountId, first, last);
        }

        return transactions.stream()
                .map(TransactionResponse::from)
                .toList();
    }
}
