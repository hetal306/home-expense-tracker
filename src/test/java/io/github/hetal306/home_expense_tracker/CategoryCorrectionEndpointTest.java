package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.category.CategoryRule;
import io.github.hetal306.home_expense_tracker.category.CategoryRuleRepository;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
import io.github.hetal306.home_expense_tracker.transaction.Fingerprint;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/**
 * End-to-end tests for PATCH /api/transactions/{id}: the correction itself and the rule learned from it.
 * Not @Transactional: the server commits its own transaction, so cleanDatabase() empties the tables.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CategoryCorrectionEndpointTest {

    @LocalServerPort
    int port;

    @Autowired
    AccountRepository accountRepository;
    @Autowired
    StatementImportRepository importRepository;
    @Autowired
    TransactionRepository transactionRepository;
    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    CategoryRuleRepository ruleRepository;

    private StatementImport giro;
    private StatementImport card;
    private int nextDay = 1;

    @BeforeEach
    void createAccounts() {
        giro = statementOf("Test Giro", AccountType.CHECKING);
        card = statementOf("Test Card", AccountType.CREDIT_CARD);
    }

    @AfterEach
    void cleanDatabase() {
        // Learned rules point at an account, so they go before the accounts. The V3 defaults stay.
        ruleRepository.deleteAll(learnedRules());
        transactionRepository.deleteAllInBatch();
        importRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    // ---------------------------------------------------------------- correcting and learning

    @Test
    void correctionSetsTheCategoryAndReportsTheLearnedRule() {
        long id = stored(giro, "Kartenzahlung Bäckerei Muster");

        correct(id, "Eating out")
                .statusCode(200)
                .body("transaction.id", equalTo((int) id))
                .body("transaction.category", equalTo("Eating out"))
                .body("learnedPattern", equalTo("BÄCKEREI MUSTER"))
                .body("otherTransactionsCategorised", equalTo(0));

        categories().body("category", contains("Eating out"));
    }

    @Test
    void learnedRuleAlsoCategorisesOtherStoredTransactionsOfThisAccountOnly() {
        long id = stored(giro, "Kartenzahlung Bäckerei Muster");
        stored(giro, "Kartenzahlung Bäckerei Muster 2026-02-02T08:00");
        stored(giro, "Lastschrift Stadtwerke Musterstadt");
        stored(card, "BÄCKEREI MUSTER Musterstadt");

        correct(id, "Eating out")
                .statusCode(200)
                .body("otherTransactionsCategorised", equalTo(1));

        categories().body("category", contains("Eating out", "Eating out", null, null));
    }

    @Test
    void correctionBeatsADefaultRuleButKeepsCategoriesAlreadySet() {
        long first = stored(giro, "Kartenzahlung Rewe Cafe");
        long second = stored(giro, "Kartenzahlung Rewe Cafe");
        correct(first, "Groceries").body("learnedPattern", nullValue());   // the default REWE rule says so already

        correct(second, "Eating out").body("learnedPattern", equalTo("REWE CAFE"));
        stored(giro, "Kartenzahlung Rewe Cafe");
        correct(stored(giro, "Lastschrift Stadtwerke Musterstadt"), "Utilities")   // runs all rules again
                .body("otherTransactionsCategorised", equalTo(1));

        categories().body("category", contains("Groceries", "Eating out", "Eating out", "Utilities"));
    }

    @Test
    void correctingAgainChangesTheRuleInsteadOfAddingASecondOne() {
        long id = stored(giro, "Kartenzahlung Bäckerei Muster");

        correct(id, "Groceries").statusCode(200);
        correct(id, "Eating out").statusCode(200).body("learnedPattern", equalTo("BÄCKEREI MUSTER"));

        assertThat(learnedRules()).hasSize(1);
        assertThat(learnedRules().getFirst().getCategory().getId())
                .isEqualTo(categoryRepository.findByName("Eating out").orElseThrow().getId());
    }

    @Test
    void noRuleIsLearnedWhenTheDescriptionNamesNoShop() {
        long id = stored(giro, "Kartenzahlung 2026-02-05T08:00");
        stored(giro, "Kartenzahlung Bäckerei Muster");

        correct(id, "Shopping")
                .statusCode(200)
                .body("transaction.category", equalTo("Shopping"))
                .body("learnedPattern", nullValue());

        categories().body("category", contains("Shopping", null));
        assertThat(learnedRules()).isEmpty();
    }

    @Test
    void onlyThisOnceChangesTheTransactionButLearnsNothing() {
        long id = stored(giro, "Kartenzahlung Bäckerei Muster");
        stored(giro, "Kartenzahlung Bäckerei Muster 2026-02-02T08:00");

        patch(id, "{\"category\": \"Shopping\", \"onlyThisOnce\": true}")
                .statusCode(200)
                .body("transaction.category", equalTo("Shopping"))
                .body("learnedPattern", nullValue())
                .body("otherTransactionsCategorised", equalTo(0));

        categories().body("category", contains("Shopping", null));
        assertThat(learnedRules()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"false", "null"})
    void onlyThisOnceFalseOrNullStillLearns(String value) {
        patch(stored(giro, "Kartenzahlung Bäckerei Muster"),
                "{\"category\": \"Eating out\", \"onlyThisOnce\": " + value + "}")
                .statusCode(200)
                .body("learnedPattern", equalTo("BÄCKEREI MUSTER"));
    }

    @Test
    void onlyThisOnceThatIsNotABooleanIs400() {
        patch(stored(giro, "Kartenzahlung Bäckerei Muster"), "{\"category\": \"Shopping\", \"onlyThisOnce\": \"maybe\"}")
                .statusCode(400)
                .contentType("application/problem+json");
        assertThat(learnedRules()).isEmpty();
    }

    // ---------------------------------------------------------------- errors

    @Test
    void unknownTransactionIs404() {
        correct(999_999_999L, "Groceries")
                .statusCode(404)
                .contentType("application/problem+json")
                .body("title", equalTo("Transaction not found"))
                .body("detail", containsString("999999999"));
    }

    @Test
    void unknownCategoryIs422ListsTheValidOnesAndChangesNothing() {
        long id = stored(giro, "Kartenzahlung Bäckerei Muster");

        correct(id, "Lebensmittel")
                .statusCode(422)
                .contentType("application/problem+json")
                .body("title", equalTo("Unknown category"))
                .body("detail", containsString("'Lebensmittel'"))
                .body("detail", containsString("Groceries, Health"));

        categories().body("category", contains(nullValue()));
        assertThat(learnedRules()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"category\": null}", "{\"category\": \"  \"}"})
    void missingCategoryIs400AndNamesTheField(String body) {
        patch(stored(giro, "Kartenzahlung Bäckerei Muster"), body)
                .statusCode(400)
                .contentType("application/problem+json")
                .body("detail", containsString("category is required"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{\"category\": "})
    void unreadableBodyIs400(String body) {
        patch(stored(giro, "Kartenzahlung Bäckerei Muster"), body)
                .statusCode(400)
                .contentType("application/problem+json");
    }

    // ---------------------------------------------------------------- helpers

    private ValidatableResponse correct(long id, String category) {
        return patch(id, "{\"category\": \"" + category + "\"}");
    }

    private ValidatableResponse patch(long id, String body) {
        return given().port(port)
                .contentType(ContentType.JSON)
                .body(body)
                .when().patch("/api/transactions/{id}", id)
                .then().log().ifValidationFails();
    }

    private ValidatableResponse categories() {
        return given().port(port)
                .queryParam("month", "2026-02")
                .when().get("/api/transactions")
                .then().log().ifValidationFails()
                .statusCode(200);
    }

    /**
     * An uncategorised transaction in February 2026. Each one is a day later, so the list keeps this order.
     */
    private long stored(StatementImport statement, String description) {
        LocalDate date = LocalDate.of(2026, 2, nextDay++);
        BigDecimal amount = new BigDecimal("-10.00");
        return transactionRepository.save(new Transaction(statement, date, amount, "EUR", description,
                Fingerprint.of(date, amount, description, 1))).getId();
    }

    private StatementImport statementOf(String accountName, AccountType type) {
        Account account = accountRepository.save(new Account(accountName, type, "Test Bank", "EUR"));
        return importRepository.save(new StatementImport(account, "test.pdf", "hash-" + accountName));
    }

    private List<CategoryRule> learnedRules() {
        return ruleRepository.findAll().stream()
                .filter(rule -> rule.getAccount() != null)
                .toList();
    }
}
