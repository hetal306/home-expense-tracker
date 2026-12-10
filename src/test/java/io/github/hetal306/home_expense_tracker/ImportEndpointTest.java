package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.importing.ImportStatus;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.common.config.NumberReturnType;
import io.restassured.config.RestAssuredConfig;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static io.restassured.RestAssured.given;
import static io.restassured.config.JsonConfig.jsonConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

/**
 * End-to-end tests for POST /api/imports: real HTTP, real PDFs (generated), real PostgreSQL.
 * <p>
 * NOT @Transactional, unlike the repository tests: the request is handled on a server thread with its
 * own transaction, which COMMITS. So we clean the tables ourselves after each test (see cleanDatabase).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportEndpointTest {

    // A MADE-UP Sparkasse Kontoauszug (only the line shapes are real). Two identical card payments
    // on the same day test occurrence counting. It adds up: 500,00 - 4,00 - 4,00 - 50,00 + 100,00 = 542,00
    private static final List<String> SPARKASSE_LINES = List.of(
            "S Sparkasse",
            "Sparkasse Musterstadt",
            "Kontoauszug 3/2026 Seite 1 von 1",
            "Datum Erläuterung Betrag EUR",
            "Kontostand am 01.02.2026, Auszug Nr. 2 500,00",
            "05.02.2026 Kartenzahlung -4,00",
            "Bäckerei Muster",
            "05.02.2026 Kartenzahlung -4,00",
            "Bäckerei Muster",
            "10.02.2026 Lastschrift -50,00",
            "Stadtwerke Musterstadt Strom",
            "20.02.2026 Gutschrift 100,00",
            "Max Freund Rückzahlung",
            "Kontostand am 01.03.2026 um 06:00 Uhr 542,00");

    // A MADE-UP Advanzia bill. Bank's view: 100,00 + 20,00 - 100,00 = 20,00 (we store it negated).
    private static final List<String> CREDIT_CARD_LINES = List.of(
            "RECHNUNG",
            "Advanzia Bank S.A., Postfach 0000, D-00000 Musterstadt",
            "Abrechnung vom 02.02.2026 bis 01.03.2026 Rechnung vom 01.03.2026",
            "Datum Beschreibung Ort Betrag EUR",
            "ALTER SALDO 100,00",
            "10.02.2026 BUCHHANDLUNG MUSTER Musterstadt 20,00",
            "15.02.2026 EINZAHLUNG -100,00",
            "01.03.2026 NEUER SALDO 20,00");

    // By default REST Assured reads JSON numbers as float/double, so 542.00 would come back as 542.0f.
    // For money we want exact BigDecimal values, compared with comparesEqualTo (like compareTo).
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

    // Shared request settings (port, path, config), so each test only says what's different.
    private RequestSpecification spec;

    @BeforeEach
    void setUp() {
        spec = new RequestSpecBuilder()
                .setPort(port)
                .setBasePath("/api/imports")
                .setConfig(MONEY_AS_BIG_DECIMAL)
                .build();
    }

    @AfterEach
    void cleanDatabase() {
        // Children first, then parents: transactions -> imports -> accounts (foreign keys).
        // Important for OTHER test classes too: they create an account called "Sparkasse Giro",
        // which would clash with a leftover one from here (the name is UNIQUE).
        transactionRepository.deleteAllInBatch();
        importRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    // ---------------------------------------------------------------- happy paths

    @Test
    void importsASparkasseStatement() {
        upload("kontoauszug.pdf", TestPdfs.withLines(SPARKASSE_LINES.toArray(String[]::new)))
                .statusCode(201)
                .body("importId", notNullValue())
                .body("account", equalTo("Sparkasse Giro"))
                .body("fileName", equalTo("kontoauszug.pdf"))
                .body("periodStart", equalTo("2026-02-01"))
                .body("periodEnd", equalTo("2026-03-01"))
                .body("openingBalance", comparesEqualTo(new BigDecimal("500.00")))
                .body("closingBalance", comparesEqualTo(new BigDecimal("542.00")))
                .body("transactionsImported", equalTo(4))
                .body("duplicatesSkipped", equalTo(0))
                .body("balanceCheck", equalTo("PASSED"));

        // The API said it worked; now check what really is in the database.
        List<StatementImport> imports = importRepository.findAll();
        assertThat(imports).hasSize(1);
        assertThat(imports.getFirst().getStatus()).isEqualTo(ImportStatus.COMPLETED);
        assertThat(imports.getFirst().getFileHash()).hasSize(64);

        assertThat(transactionRepository.findAll())
                .extracting(transaction -> transaction.getAmount().toPlainString())
                .containsExactlyInAnyOrder("-4.00", "-4.00", "-50.00", "100.00");
    }

    @Test
    void twoIdenticalLinesInOneStatementAreBothKept() {
        upload("kontoauszug.pdf", TestPdfs.withLines(SPARKASSE_LINES.toArray(String[]::new)))
                .statusCode(201);

        List<Transaction> coffees = transactionRepository.findAll().stream()
                .filter(transaction -> transaction.getDescription().equals("Kartenzahlung Bäckerei Muster"))
                .toList();
        assertThat(coffees).hasSize(2);
        // Occurrence 1 and 2 -> different fingerprints, so the UNIQUE constraint lets both in.
        assertThat(coffees.get(0).getFingerprint()).isNotEqualTo(coffees.get(1).getFingerprint());
    }

    @Test
    void importsACreditCardBillWithItsOwnParser() {
        upload("rechnung.pdf", TestPdfs.withLines(CREDIT_CARD_LINES.toArray(String[]::new)))
                .statusCode(201)
                .body("account", equalTo("Advanzia Mastercard"))
                .body("openingBalance", comparesEqualTo(new BigDecimal("-100.00")))  // debt = negative
                .body("closingBalance", comparesEqualTo(new BigDecimal("-20.00")))
                .body("transactionsImported", equalTo(2));
    }

    @Test
    void sameStatementInANewFileSkipsTransactionsAlreadyStored() {
        upload("kontoauszug.pdf", TestPdfs.withLines(SPARKASSE_LINES.toArray(String[]::new)))
                .statusCode(201);

        // Same month downloaded again: one extra line makes the file bytes (and hash) different,
        // so it is NOT rejected as the same file, but every transaction is already stored.
        List<String> downloadedAgain = new ArrayList<>(SPARKASSE_LINES);
        downloadedAgain.add("Erneut heruntergeladen");

        upload("kontoauszug-again.pdf", TestPdfs.withLines(downloadedAgain.toArray(String[]::new)))
                .statusCode(201)
                .body("transactionsImported", equalTo(0))
                .body("duplicatesSkipped", equalTo(4));

        assertThat(transactionRepository.count()).isEqualTo(4);
        assertThat(importRepository.count()).isEqualTo(2);
        assertThat(accountRepository.count()).isEqualTo(1);   // same account reused, not created twice
    }

    // ---------------------------------------------------------------- bad files

    @Test
    void sameFileTwiceIsRejected() {
        byte[] pdf = TestPdfs.withLines(SPARKASSE_LINES.toArray(String[]::new));
        upload("kontoauszug.pdf", pdf).statusCode(201);

        upload("renamed.pdf", pdf)   // a new name doesn't help: the hash is of the bytes
                .statusCode(409)
                .contentType("application/problem+json")
                .body("title", equalTo("Already imported"))
                .body("detail", equalTo("This exact file was already imported."));

        assertThat(importRepository.count()).isEqualTo(1);
    }

    @Test
    void emptyFileIsRejected() {
        upload("empty.pdf", new byte[0])
                .statusCode(400)
                .contentType("application/problem+json")
                .body("title", equalTo("Unreadable file"))
                .body("detail", equalTo("The uploaded file is empty."));
    }

    @Test
    void fileThatIsNotAPdfIsRejected() {
        upload("notes.pdf", "just some text, not a PDF".getBytes())
                .statusCode(400)
                .body("detail", equalTo("File is not a readable PDF."));
    }

    @Test
    void scannedPdfWithoutTextIsRejected() {
        upload("scan.pdf", TestPdfs.withLines())   // a page with no text, like a scanned image
                .statusCode(400)
                .body("detail", containsString("no text"));
    }

    @Test
    void unknownLayoutIsRejected() {
        byte[] otherBank = TestPdfs.withLines(
                "Musterbank AG", "Account statement", "01.02.2026 Coffee -4,00");

        upload("other-bank.pdf", otherBank)
                .statusCode(422)
                .body("title", equalTo("Unknown statement layout"))
                .body("detail", containsString("Sparkasse Giro"));   // the message lists what IS supported
    }

    @Test
    void statementThatDoesNotAddUpIsRejectedAndNothingIsSaved() {
        List<String> wrongClosing = SPARKASSE_LINES.stream()
                .map(line -> line.replace("Uhr 542,00", "Uhr 543,00"))
                .toList();

        upload("kontoauszug.pdf", TestPdfs.withLines(wrongClosing.toArray(String[]::new)))
                .statusCode(422)
                .body("title", equalTo("Balance check failed"))
                .body("difference", comparesEqualTo(new BigDecimal("1.00")));

        // All checks run BEFORE the first write, so not even the account was created.
        assertThat(importRepository.count()).isZero();
        assertThat(transactionRepository.count()).isZero();
        assertThat(accountRepository.count()).isZero();
    }

    // ---------------------------------------------------------------- bad requests (Spring's own errors)

    @Test
    void requestWithoutFilePartIsRejected() {
        given().spec(spec)
                .multiPart("document", "kontoauszug.pdf", new byte[]{1, 2, 3}, "application/pdf")  // wrong part name
                .when().post()
                .then().log().ifValidationFails()
                .statusCode(400);
    }

    @Test
    void fileOverTheSizeLimitIsRejected() {
        byte[] tooBig = new byte[1024 * 1024 + 1];   // 1 MB + 1 byte; the limit is 1 MB

        upload("huge.pdf", tooBig)
                .statusCode(413);   // Payload Too Large
    }

    /**
     * Sends a multipart request with one part called "file" - what curl -F "file=@..." does.
     */
    private ValidatableResponse upload(String fileName, byte[] content) {
        return given().spec(spec)
                .multiPart("file", fileName, content, "application/pdf")
                .log().ifValidationFails()   // print the request only if an assertion fails
                .when()
                .post()
                .then()
                .log().ifValidationFails();  // ...and the response
    }
}
