package io.github.hetal306.home_expense_tracker.transaction;

import io.github.hetal306.home_expense_tracker.account.AccountNotFoundException;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.category.CategorisationService;
import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.category.UnknownCategoryException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Reads stored transactions for the API and corrects their category.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final CategorisationService categorisationService;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository,
                              CategoryRepository categoryRepository,
                              CategorisationService categorisationService) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.categorisationService = categorisationService;
    }

    /**
     * All transactions booked in the given month, oldest first.
     *
     * @param accountId only this account; null = all accounts
     * @throws AccountNotFoundException if accountId is given but doesn't exist
     */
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

    /**
     * Sets the category by hand. With {@code learnRule}, also learns a rule from it and applies that rule
     * to everything stored that has no category yet.
     *
     * @throws TransactionNotFoundException if the id doesn't exist
     * @throws UnknownCategoryException     if there is no category with this name
     */
    @Transactional
    public ChangeCategoryResult changeCategory(Long transactionId, String categoryName, boolean learnRule) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));
        Category category = categoryRepository.findByName(categoryName)
                .orElseThrow(() -> new UnknownCategoryException(categoryName, categoryNames()));

        transaction.categorise(category);
        Optional<String> learnedPattern = learnRule ? categorisationService.learnFrom(transaction) : Optional.empty();
        int others = learnedPattern.isPresent() ? categorisationService.categoriseUncategorised() : 0;

        return new ChangeCategoryResult(TransactionResponse.from(transaction), learnedPattern.orElse(null), others);
    }

    private List<String> categoryNames() {
        return categoryRepository.findAll().stream()
                .map(Category::getName)
                .sorted()
                .toList();
    }
}
