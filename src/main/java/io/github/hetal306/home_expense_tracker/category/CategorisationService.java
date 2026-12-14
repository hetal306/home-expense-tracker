package io.github.hetal306.home_expense_tracker.category;

import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Applies the category rules to stored transactions.
 */
@Service
public class CategorisationService {

    private final CategoryRuleRepository ruleRepository;
    private final TransactionRepository transactionRepository;

    public CategorisationService(CategoryRuleRepository ruleRepository,
                                 TransactionRepository transactionRepository) {
        this.ruleRepository = ruleRepository;
        this.transactionRepository = transactionRepository;
    }

    /**
     * Runs the rules on every transaction without a category, from all accounts and months, so a
     * rule also reaches transactions stored before it existed.
     * A transaction that already has a category is never changed: it may be a manual choice.
     *
     * @return how many transactions got a category
     */
    @Transactional
    public int categoriseUncategorised() {
        List<CategoryRule> rules = ruleRepository.findAll();
        int categorised = 0;

        for (Transaction transaction : transactionRepository.findByCategoryIsNull()) {
            Optional<CategoryRule> rule = CategoryRuleMatcher.bestMatch(
                    rules, transaction.getDescription(), transaction.getAccount().getId());
            if (rule.isPresent()) {
                transaction.categorise(rule.get().getCategory());
                categorised++;
            }
        }
        return categorised;
    }
}
