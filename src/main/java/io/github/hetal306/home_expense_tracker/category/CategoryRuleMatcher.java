package io.github.hetal306.home_expense_tracker.category;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Picks the category rule for one transaction description.
 * <p>
 * A rule matches if a word in the description starts with its pattern (ignoring case and extra spaces)
 * and it is either for all accounts or for this transaction's account. "ALDI" matches "ALDI SUED" and
 * "ALDISUED", but not "GARIBALDI". When several match:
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
                .filter(rule -> containsAtWordStart(text, rule.getPattern()))
                .min(MOST_SPECIFIC_FIRST);
    }

    /**
     * Checks every occurrence, not just the first: in "BREWERY REWE MARKT" only the second REWE counts.
     */
    private static boolean containsAtWordStart(String text, String pattern) {
        for (int at = text.indexOf(pattern); at >= 0; at = text.indexOf(pattern, at + 1)) {
            if (isWordStart(text, at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Not the regex {@code \b}: by default it doesn't count umlauts as letters, so it would see a word start
     * after the "Ü" in "MENÜPENNY".
     */
    private static boolean isWordStart(String text, int at) {
        return at == 0
                || !Character.isLetterOrDigit(text.charAt(at - 1))
                || !Character.isLetterOrDigit(text.charAt(at));   // "*SHOP" in "PAYPAL*SHOP"
    }
}
