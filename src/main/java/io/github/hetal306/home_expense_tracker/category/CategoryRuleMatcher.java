package io.github.hetal306.home_expense_tracker.category;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Picks the category rule for one transaction description.
 * <p>
 * A rule matches if its pattern appears anywhere in the description (ignoring case and extra spaces)
 * and it is either for all accounts or for this transaction's account. When several match:
 * <ol>
 *   <li>a rule for this account beats a rule for all accounts ("EINZAHLUNG" on the card = Own transfer)</li>
 *   <li>then the longer pattern wins: it is more specific ("REWE TO GO" beats "REWE")</li>
 *   <li>then the newer rule wins (higher id): the latest decision counts</li>
 * </ol>
 */
public final class CategoryRuleMatcher {

    private static final Comparator<CategoryRule> MOST_SPECIFIC_FIRST =
            Comparator.comparing((CategoryRule rule) -> rule.getAccount() == null)   // account rules first
                    .thenComparing(rule -> rule.getPattern().length(), Comparator.reverseOrder())
                    .thenComparing(CategoryRule::getId, Comparator.nullsLast(Comparator.<Long>reverseOrder()));

    private CategoryRuleMatcher() {
    }

    /**
     * @param accountId the transaction's account
     * @return the winning rule, or empty if none matches (the transaction stays uncategorised)
     */
    public static Optional<CategoryRule> bestMatch(List<CategoryRule> rules, String description, Long accountId) {
        String text = CategoryRule.normalise(description);
        return rules.stream()
                .filter(rule -> rule.getAccount() == null || rule.getAccount().getId().equals(accountId))
                .filter(rule -> text.contains(rule.getPattern()))
                .min(MOST_SPECIFIC_FIRST);
    }
}
