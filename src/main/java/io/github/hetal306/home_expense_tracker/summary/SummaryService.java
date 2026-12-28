package io.github.hetal306.home_expense_tracker.summary;

import io.github.hetal306.home_expense_tracker.account.AccountNotFoundException;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Builds the monthly summary from the same month query as GET /api/transactions, so the list and the
 * summary always cover the same transactions.
 */
@Service
public class SummaryService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    public SummaryService(TransactionRepository transactionRepository, AccountRepository accountRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
    }

    /**
     * @param accountId only this account; null = all accounts
     * @throws AccountNotFoundException if accountId is given but doesn't exist (an empty summary would
     *                                  look like "no spending")
     */
    @Transactional(readOnly = true)
    public MonthlySummary summarise(YearMonth month, Long accountId) {
        LocalDate first = month.atDay(1);
        LocalDate last = month.atEndOfMonth();

        List<Transaction> transactions;
        if (accountId == null) {
            transactions = transactionRepository.findByBookingDateBetweenOrderByBookingDateAscIdAsc(first, last);
        } else {
            if (!accountRepository.existsById(accountId)) {
                throw new AccountNotFoundException(accountId);
            }
            transactions = transactionRepository
                    .findByAccountIdAndBookingDateBetweenOrderByBookingDateAscIdAsc(accountId, first, last);
        }
        return MonthlySummary.of(month, accountId, transactions);
    }
}
