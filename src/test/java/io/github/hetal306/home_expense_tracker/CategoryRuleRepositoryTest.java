package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.category.CategoryRule;
import io.github.hetal306.home_expense_tracker.category.CategoryRuleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "logging.level.org.hibernate.SQL=debug")
@Import(TestcontainersConfiguration.class)
@Transactional
class CategoryRuleRepositoryTest {

    @Autowired
    CategoryRuleRepository ruleRepository;
    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    EntityManager entityManager;

    // ---------------------------------------------------------------- default rules from V3

    @Test
    void migrationInsertsTheDefaultRules() {
        assertThat(ruleRepository.findAll())
                .extracting(CategoryRule::getPattern)
                .containsExactlyInAnyOrder("REWE", "EDEKA", "LIDL", "ALDI", "KAUFLAND", "NETTO", "PENNY",
                        "ENTGELTABRECHNUNG");
    }

    @Test
    void defaultRulesPointToTheirCategoriesAndApplyToAllAccounts() {
        for (CategoryRule rule : ruleRepository.findAll()) {
            String expected = rule.getPattern().equals("ENTGELTABRECHNUNG") ? "Bank fees" : "Groceries";
            assertThat(rule.getCategory().getName()).as(rule.getPattern()).isEqualTo(expected);
            assertThat(rule.getAccount()).as(rule.getPattern()).isNull();
        }
    }

    // ---------------------------------------------------------------- pattern

    @Test
    void patternIsStoredNormalised() {
        CategoryRule saved = ruleRepository.save(new CategoryRule("  rewe   to go ", category("Eating out"), null));

        entityManager.flush();
        entityManager.clear();

        assertThat(ruleRepository.findById(saved.getId()).orElseThrow().getPattern()).isEqualTo("REWE TO GO");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "a", " b "})
    void patternShorterThanTwoCharactersIsRejected(String pattern) {
        // It would match almost every description.
        assertThatThrownBy(() -> new CategoryRule(pattern, category("Groceries"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------------------------------------------------------------- one rule per pattern and account

    @Test
    void samePatternForAllAccountsTwiceIsRejected() {
        // "rewe" is "REWE" after normalising, and REWE is a default rule.
        // This needs NULLS NOT DISTINCT in V3: a plain UNIQUE would let two NULL accounts through.
        assertThatThrownBy(() -> ruleRepository.saveAndFlush(new CategoryRule("rewe", category("Shopping"), null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void samePatternForOneAccountIsAllowedNextToTheGeneralRule() {
        Account card = accountRepository.save(new Account("Test Card", AccountType.CREDIT_CARD, "Test Bank", "EUR"));

        CategoryRule saved = ruleRepository.saveAndFlush(new CategoryRule("REWE", category("Shopping"), card));

        assertThat(saved.getId()).isNotNull();
    }

    @Test
    void samePatternForTheSameAccountTwiceIsRejected() {
        Account card = accountRepository.save(new Account("Test Card", AccountType.CREDIT_CARD, "Test Bank", "EUR"));
        ruleRepository.saveAndFlush(new CategoryRule("EINZAHLUNG", category("Own transfer"), card));

        assertThatThrownBy(() -> ruleRepository.saveAndFlush(
                new CategoryRule("Einzahlung", category("Other income"), card)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Category category(String name) {
        return categoryRepository.findByName(name).orElseThrow();
    }
}
