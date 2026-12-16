package io.github.hetal306.home_expense_tracker.category;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Applies the category rules to stored transactions, and learns new rules from manual corrections.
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

    /**
     * Turns a manual correction into a rule: call it after the transaction got its new category.
     * <p>
     * The rule is only for the transaction's account. The pattern is a guess, so a wrong one stays
     * contained, and account rules beat the general defaults, so the correction wins over them.
     * If this account already has a rule with the same pattern, the latest correction counts.
     *
     * @return the pattern of the rule that was created or changed; empty if the rules already give
     * this category, or if the description doesn't name a shop or payee
     */
    @Transactional
    public Optional<String> learnFrom(Transaction transaction) {
        Category category = transaction.getCategory();
        Account account = transaction.getAccount();

        boolean alreadyKnown = CategoryRuleMatcher
                .bestMatch(ruleRepository.findAll(), transaction.getDescription(), account.getId())
                .filter(rule -> rule.getCategory().getId().equals(category.getId()))
                .isPresent();
        if (alreadyKnown) {
            return Optional.empty();
        }

        Optional<String> pattern = RulePatternGuesser.guess(transaction.getDescription());
        pattern.ifPresent(text -> ruleRepository.findByPatternAndAccount(text, account)
                .ifPresentOrElse(
                        rule -> rule.changeCategory(category),
                        () -> ruleRepository.save(new CategoryRule(text, category, account))));
        return pattern;
    }
}
