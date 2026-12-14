package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.category.CategoryRule;
import io.github.hetal306.home_expense_tracker.category.CategoryRuleMatcher;
import io.github.hetal306.home_expense_tracker.category.CategoryRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which rule wins. Rules are saved (rolled back after each test) because ties are broken by id.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class CategoryRuleMatcherTest {

    @Autowired
    CategoryRuleRepository ruleRepository;
    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    AccountRepository accountRepository;

    private Account giro;
    private Account card;
    private final List<CategoryRule> rules = new ArrayList<>();

    @BeforeEach
    void setUp() {
        // Each test brings exactly the rules it needs; the V3 defaults would only get in the way.
        ruleRepository.deleteAllInBatch();
        giro = accountRepository.save(new Account("Test Giro", AccountType.CHECKING, "Test Bank", "EUR"));
        card = accountRepository.save(new Account("Test Card", AccountType.CREDIT_CARD, "Test Bank", "EUR"));
    }

    // ---------------------------------------------------------------- matching

    @Test
    void matchesAnywhereInTheDescriptionIgnoringCase() {
        rule("rewe", "Groceries", null);

        assertThat(categoryFor("Kartenzahlung Rewe Markt GmbH Musterstadt", giro)).contains("Groceries");
    }

    @ParameterizedTest
    @CsvSource({
            "ALDI,  ALDI SUED",              // start of the description
            "ALDI,  Kartenzahlung ALDISUED", // the word may go on after the pattern
            "REWE,  PAYPAL*REWE MARKT",      // after a symbol
            "REWE,  BREWERY REWE MARKT",     // the first occurrence doesn't count, the second does
            "*SHOP, PAYPAL*SHOP"             // the pattern itself starts with a symbol
    })
    void matchesAtTheStartOfAWord(String pattern, String description) {
        rule(pattern, "Groceries", null);

        assertThat(categoryFor(description, giro)).contains("Groceries");
    }

    @ParameterizedTest
    @CsvSource({
            "REWE,  CRAFT BREWERY",
            "ALDI,  RISTORANTE GARIBALDI",
            "PENNY, MENÜPENNY",              // an umlaut is a letter too
            "24,    SHOP 1024"
    })
    void doesNotMatchInsideAWord(String pattern, String description) {
        rule(pattern, "Groceries", null);

        assertThat(categoryFor(description, giro)).isEmpty();
    }

    @Test
    void ignoresExtraSpacesInTheDescription() {
        rule("REWE TO GO", "Eating out", null);

        assertThat(categoryFor("REWE   to go  Bahnhof", giro)).contains("Eating out");
    }

    @Test
    void noMatchLeavesTheTransactionUncategorised() {
        rule("REWE", "Groceries", null);

        assertThat(categoryFor("Stadtwerke Musterstadt Strom", giro)).isEmpty();
    }

    // ---------------------------------------------------------------- which rule wins

    @Test
    void longerPatternWins() {
        rule("REWE", "Groceries", null);
        rule("REWE TO GO", "Eating out", null);

        assertThat(categoryFor("REWE TO GO Bahnhof", giro)).contains("Eating out");
        assertThat(categoryFor("REWE Markt", giro)).contains("Groceries");
    }

    @Test
    void sameLengthNewerRuleWins() {
        rule("REWE", "Groceries", null);
        rule("CITY", "Shopping", null);   // saved later = higher id; both have 4 characters

        assertThat(categoryFor("REWE CITY", giro)).contains("Shopping");
    }

    @Test
    void ruleForTheAccountBeatsTheGeneralRule() {
        rule("EINZAHLUNG", "Other income", null);
        rule("EINZAHLUNG", "Own transfer", card);

        assertThat(categoryFor("EINZAHLUNG", card)).contains("Own transfer");
        assertThat(categoryFor("EINZAHLUNG", giro)).contains("Other income");
    }

    @Test
    void ruleForTheAccountBeatsEvenALongerGeneralRule() {
        rule("EINZAHLUNG ONLINE", "Other income", null);
        rule("EINZAHLUNG", "Own transfer", card);

        assertThat(categoryFor("EINZAHLUNG ONLINE", card)).contains("Own transfer");
    }

    @Test
    void ruleForAnotherAccountIsIgnored() {
        rule("EINZAHLUNG", "Own transfer", card);

        assertThat(categoryFor("EINZAHLUNG", giro)).isEmpty();
    }

    private void rule(String pattern, String categoryName, Account account) {
        rules.add(ruleRepository.save(
                new CategoryRule(pattern, categoryRepository.findByName(categoryName).orElseThrow(), account)));
    }

    private Optional<String> categoryFor(String description, Account account) {
        return CategoryRuleMatcher.bestMatch(rules, description, account.getId())
                .map(rule -> rule.getCategory().getName());
    }
}
