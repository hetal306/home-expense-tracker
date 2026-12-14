package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.category.CategoryRule;
import io.github.hetal306.home_expense_tracker.category.CategoryRuleRepository;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
import io.github.hetal306.home_expense_tracker.transaction.Fingerprint;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

/**
 * End-to-end tests for the category rules: upload a PDF, then read the categories through the API.
 * Uses the default rules from V3 (REWE -> Groceries, ENTGELTABRECHNUNG -> Bank fees).
 * Not @Transactional: the server commits its own transaction, so cleanDatabase() empties the tables.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CategorisationEndpointTest {

    // MADE-UP statement, adds up: 100,00 - 20,00 - 4,00 - 6,00 = 70,00
    // Two lines match a default rule, the bakery matches none.
    private static final byte[] SPARKASSE_PDF = TestPdfs.withLines(
            "S Sparkasse",
            "Kontoauszug 3/2026 Seite 1 von 1",
            "Datum Erläuterung Betrag EUR",
            "Kontostand am 01.02.2026, Auszug Nr. 2 100,00",
            "05.02.2026 Kartenzahlung -20,00",
            "Rewe Markt Musterstadt",
            "06.02.2026 Kartenzahlung -4,00",
            "Bäckerei Muster",
            "28.02.2026 Entgeltabrechnung -6,00",
            "siehe Anlage Nr. 1",
            "Kontostand am 01.03.2026 um 06:00 Uhr 70,00");

    // MADE-UP bill, adds up: 100,00 + 30,00 - 100,00 = 30,00. No line matches a default rule.
    private static final byte[] CREDIT_CARD_PDF = TestPdfs.withLines(
            "Advanzia Bank S.A., Postfach 0000, D-00000 Musterstadt",
            "Abrechnung vom 02.02.2026 bis 01.03.2026 Rechnung vom 01.03.2026",
            "ALTER SALDO 100,00",
            "10.02.2026 BUCHHANDLUNG MUSTER Musterstadt 30,00",
            "15.02.2026 EINZAHLUNG -100,00",
            "01.03.2026 NEUER SALDO 30,00");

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

    @AfterEach
    void cleanDatabase() {
        // Rules for one account point at it, so they go before the accounts. The V3 defaults stay.
        ruleRepository.deleteAll(ruleRepository.findAll().stream()
                .filter(rule -> rule.getAccount() != null)
                .toList());
        transactionRepository.deleteAllInBatch();
        importRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    @Test
    void uploadCategorisesMatchingTransactionsAndLeavesTheRestEmpty() {
        upload(SPARKASSE_PDF)
                .statusCode(201)
                .body("transactionsImported", equalTo(3))
                .body("transactionsCategorised", equalTo(2))
                .body("olderTransactionsCategorised", equalTo(0));

        transactionsOf("2026-02")
                .body("category", contains("Groceries", null, "Bank fees"));
    }

    @Test
    void uploadAlsoCategorisesOlderTransactionsOfOtherAccounts() {
        storedEarlier("REWE MARKT MUSTERSTADT", null);

        upload(CREDIT_CARD_PDF)
                .statusCode(201)
                .body("transactionsCategorised", equalTo(0))
                .body("olderTransactionsCategorised", equalTo(1));

        transactionsOf("2025-11").body("category", contains("Groceries"));
    }

    @Test
    void existingCategoryIsNeverOverwritten() {
        // REWE would be Groceries by rule, but somebody decided otherwise.
        storedEarlier("REWE MARKT MUSTERSTADT", category("Shopping"));

        upload(CREDIT_CARD_PDF)
                .statusCode(201)
                .body("olderTransactionsCategorised", equalTo(0));

        transactionsOf("2025-11").body("category", contains("Shopping"));
    }

    @Test
    void ruleForOneAccountIsUsedOnUpload() {
        // Same name as the parser uses, so the upload finds this account instead of creating one.
        Account card = accountRepository.save(
                new Account("Advanzia Mastercard", AccountType.CREDIT_CARD, "Advanzia Bank", "EUR"));
        ruleRepository.save(new CategoryRule("EINZAHLUNG", category("Own transfer"), card));

        upload(CREDIT_CARD_PDF)
                .statusCode(201)
                .body("transactionsCategorised", equalTo(1));

        transactionsOf("2026-02").body("category", contains(null, "Own transfer"));
    }

    private ValidatableResponse upload(byte[] pdf) {
        return given().port(port)
                .multiPart("file", "statement.pdf", pdf, "application/pdf")
                .when().post("/api/imports")
                .then().log().ifValidationFails();
    }

    private ValidatableResponse transactionsOf(String month) {
        return given().port(port)
                .queryParam("month", month)
                .when().get("/api/transactions")
                .then().log().ifValidationFails()
                .statusCode(200);
    }

    /**
     * A transaction from November 2025 on another account, saved without running the rules.
     */
    private void storedEarlier(String description, Category category) {
        Account account = accountRepository.save(
                new Account("Test Giro", AccountType.CHECKING, "Test Bank", "EUR"));
        StatementImport earlier = importRepository.save(new StatementImport(account, "earlier.pdf", "hash-earlier"));
        LocalDate date = LocalDate.of(2025, 11, 5);
        BigDecimal amount = new BigDecimal("-10.00");
        Transaction transaction = new Transaction(earlier, date, amount, "EUR", description,
                Fingerprint.of(date, amount, description, 1));
        transaction.categorise(category);
        transactionRepository.save(transaction);
    }

    private Category category(String name) {
        return categoryRepository.findByName(name).orElseThrow();
    }
}
