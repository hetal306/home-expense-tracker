package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
import io.github.hetal306.home_expense_tracker.transaction.Fingerprint;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.common.config.NumberReturnType;
import io.restassured.config.RestAssuredConfig;
import io.restassured.specification.RequestSpecification;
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

import static io.restassured.RestAssured.given;
import static io.restassured.config.JsonConfig.jsonConfig;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/**
 * End-to-end tests for GET /api/summary. Data is arranged through the repositories (made-up amounts),
 * then read through HTTP. Not @Transactional (the server must see committed data), so cleanDatabase()
 * empties the tables.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SummaryEndpointTest {

    private static final RestAssuredConfig MONEY_AS_BIG_DECIMAL = RestAssuredConfig.config()
            .jsonConfig(jsonConfig().numberReturnType(NumberReturnType.BIG_DECIMAL));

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

    private RequestSpecification spec;
    private Account giro;

    @BeforeEach
    void setUp() {
        spec = new RequestSpecBuilder()
                .setPort(port)
                .setBasePath("/api/summary")
                .setConfig(MONEY_AS_BIG_DECIMAL)
                .build();

        giro = accountRepository.save(new Account("Test Giro", AccountType.CHECKING, "Test Bank", "EUR"));
        Account card = accountRepository.save(new Account("Test Card", AccountType.CREDIT_CARD, "Test Bank", "EUR"));
        StatementImport giroImport = importRepository.save(new StatementImport(giro, "giro.pdf", "hash-giro"));
        StatementImport cardImport = importRepository.save(new StatementImport(card, "card.pdf", "hash-card"));

        // February 2026. Its edges (1st, 28th) count; 31 January and 1 March must not.
        save(giroImport, "2026-02-01", "2500.00", "Salary");
        save(giroImport, "2026-02-03", "-700.00", "Rent");
        save(giroImport, "2026-02-28", "-20.00", "Groceries");
        save(giroImport, "2026-02-20", "-300.00", "Own transfer");   // Giro pays the card bill
        save(cardImport, "2026-02-20", "300.00", "Own transfer");    // the card receives it
        save(cardImport, "2026-02-10", "-30.00", "Groceries");
        save(cardImport, "2026-02-12", "-15.00", null);              // not categorised yet
        save(giroImport, "2026-01-31", "-99.00", "Groceries");
        save(giroImport, "2026-03-01", "-99.00", "Groceries");
    }

    @AfterEach
    void cleanDatabase() {
        transactionRepository.deleteAllInBatch();
        importRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    @Test
    void summarisesOneMonthOfAllAccounts() {
        given().spec(spec).queryParam("month", "2026-02")
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                .body("month", equalTo("2026-02"))
                .body("accountId", nullValue())
                .body("income", comparesEqualTo(new BigDecimal("2500.00")))
                .body("expenses", comparesEqualTo(new BigDecimal("-765.00")))
                .body("balance", comparesEqualTo(new BigDecimal("1735.00")))
                .body("transfersLeftOut", equalTo(2))
                .body("categories.category", contains("Salary", "Rent", "Groceries", "Uncategorised"))
                .body("categories.kind", contains("INCOME", "EXPENSE", "EXPENSE", null))
                .body("categories[2].total", comparesEqualTo(new BigDecimal("-50.00")))
                .body("categories[2].transactions", equalTo(2));
    }

    @Test
    void summarisesOneAccount() {
        given().spec(spec).queryParam("month", "2026-02").queryParam("accountId", giro.getId())
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                .body("accountId", equalTo(giro.getId().intValue()))
                .body("expenses", comparesEqualTo(new BigDecimal("-720.00")))
                .body("transfersLeftOut", equalTo(1))
                .body("categories.category", contains("Salary", "Rent", "Groceries"));
    }

    @Test
    void emptyMonthIs200WithZeros() {
        given().spec(spec).queryParam("month", "2027-06")
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                .body("income", comparesEqualTo(BigDecimal.ZERO))
                .body("expenses", comparesEqualTo(BigDecimal.ZERO))
                .body("categories", empty())
                .body("transfersLeftOut", equalTo(0));
    }

    @Test
    void unknownAccountIs404() {
        given().spec(spec).queryParam("month", "2026-02").queryParam("accountId", 999_999_999)
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("title", equalTo("Account not found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-13", "february"})
    void badMonthIs400(String month) {
        given().spec(spec).queryParam("month", month)
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(400)
                .contentType("application/problem+json");
    }

    @Test
    void missingMonthIs400() {
        given().spec(spec)
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(400)
                .contentType("application/problem+json");
    }

    private void save(StatementImport statement, String date, String amount, String categoryName) {
        LocalDate bookingDate = LocalDate.parse(date);
        BigDecimal value = new BigDecimal(amount);
        String description = "Made-up " + (categoryName == null ? "line" : categoryName);
        Transaction transaction = new Transaction(statement, bookingDate, value, "EUR", description,
                Fingerprint.of(bookingDate, value, description, 1));
        if (categoryName != null) {
            transaction.categorise(categoryRepository.findByName(categoryName).orElseThrow());
        }
        transactionRepository.save(transaction);
    }
}
