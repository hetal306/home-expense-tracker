package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

/**
 * End-to-end tests for GET /api/transactions.
 * <p>
 * Arrange through the repositories (fast, exact data), act and assert through HTTP.
 * Like ImportEndpointTest: not @Transactional, so the data is committed and visible to the server,
 * and @AfterEach cleans up.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TransactionEndpointTest {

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

    private RequestSpecification spec;
    private Account giro;
    private StatementImport giroImport;

    @BeforeEach
    void setUp() {
        spec = new RequestSpecBuilder()
                .setPort(port)
                .setBasePath("/api/transactions")
                .setConfig(MONEY_AS_BIG_DECIMAL)
                .build();

        giro = accountRepository.save(new Account("Test Giro", AccountType.CHECKING, "Test Bank", "EUR"));
        Account card = accountRepository.save(new Account("Test Card", AccountType.CREDIT_CARD, "Test Bank", "EUR"));
        giroImport = importRepository.save(new StatementImport(giro, "giro.pdf", "hash-giro"));
        StatementImport cardImport = importRepository.save(new StatementImport(card, "card.pdf", "hash-card"));

        // Saved in MIXED date order on purpose: the API must sort by date, not return insert order.
        // February's edges (1st, 28th) must be in; 31 January and 1 March must be out.
        save(giroImport, "2026-02-28", "1500.00", "Last day of February");
        save(giroImport, "2026-02-14", "-5.00", "Valentine flowers");
        save(giroImport, "2026-03-01", "-30.00", "First day of March");
        save(giroImport, "2026-02-01", "-20.00", "First day of February");
        save(giroImport, "2026-01-31", "-10.00", "Last day of January");
        save(giroImport, "2026-02-14", "-3.00", "Valentine card");   // same day, stored AFTER the flowers
        save(cardImport, "2026-02-10", "-40.00", "Card payment February");
    }

    @AfterEach
    void cleanDatabase() {
        transactionRepository.deleteAllInBatch();
        importRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    // ---------------------------------------------------------------- happy paths

    @Test
    void returnsOneMonthOfOneAccountSortedByDate() {
        given().spec(spec)
                .queryParam("month", "2026-02")
                .queryParam("accountId", giro.getId())
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                // contains(...) = exactly these, in exactly this order.
                // Same day (14th): stored order, flowers before card.
                .body("description", contains(
                        "First day of February", "Valentine flowers", "Valentine card", "Last day of February"))
                .body("bookingDate", contains("2026-02-01", "2026-02-14", "2026-02-14", "2026-02-28"));
    }

    @Test
    void eachTransactionHasAllFields() {
        given().spec(spec)
                .queryParam("month", "2026-02")
                .queryParam("accountId", giro.getId())
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                .body("[3].id", notNullValue())
                .body("[3].accountId", equalTo(giro.getId().intValue()))   // small JSON integers come back as Integer
                .body("[3].account", equalTo("Test Giro"))
                .body("[3].bookingDate", equalTo("2026-02-28"))
                .body("[3].amount", comparesEqualTo(new BigDecimal("1500.00")))
                .body("[3].currency", equalTo("EUR"))
                .body("[3].description", equalTo("Last day of February"))
                .body("[3].fingerprint", equalTo(null));   // internal: must NOT leave the server
    }

    @Test
    void withoutAccountIdReturnsAllAccounts() {
        given().spec(spec)
                .queryParam("month", "2026-02")
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                .body("$", hasSize(5))                          // 4 giro + 1 card
                .body("account", hasItem("Test Card"));
    }

    @Test
    void monthWithoutTransactionsReturnsAnEmptyList() {
        given().spec(spec)
                .queryParam("month", "2025-06")
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)                                 // not 404: "nothing found" is a valid answer
                .body("$", hasSize(0));
    }

    @Test
    void februaryOfALeapYearIncludesThe29th() {
        save(giroImport, "2028-02-29", "-1.00", "Leap day");

        given().spec(spec)
                .queryParam("month", "2028-02")
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(200)
                .body("description", contains("Leap day"));
    }

    // ---------------------------------------------------------------- bad requests

    @Test
    void missingMonthIsRejected() {
        given().spec(spec)
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("detail", containsString("month"));
    }

    // One test method, run once per value. Each run shows up separately in the report.
    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "2026-2", "02-2026", "february", ""})
    void invalidMonthIsRejected(String month) {
        given().spec(spec)
                .queryParam("month", month)
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(400)
                .contentType("application/problem+json");
    }

    @Test
    void accountIdThatIsNotANumberIsRejected() {
        given().spec(spec)
                .queryParam("month", "2026-02")
                .queryParam("accountId", "abc")
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(400);
    }

    @Test
    void unknownAccountIsNotFound() {
        long unknownId = giro.getId() + 1000;   // never assume fixed ids (identity gaps)

        given().spec(spec)
                .queryParam("month", "2026-02")
                .queryParam("accountId", unknownId)
                .when().get()
                .then().log().ifValidationFails()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("title", equalTo("Account not found"))
                .body("detail", equalTo("Account " + unknownId + " does not exist."));
    }

    private void save(StatementImport from, String date, String amount, String description) {
        LocalDate bookingDate = LocalDate.parse(date);
        BigDecimal value = new BigDecimal(amount);
        transactionRepository.save(new Transaction(from, bookingDate, value, "EUR", description,
                Fingerprint.of(bookingDate, value, description, 1)));
    }
}
