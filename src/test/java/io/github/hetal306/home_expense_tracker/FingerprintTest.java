package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.transaction.Fingerprint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Plain unit tests: no Spring, no database, no Docker. Runs in milliseconds.
 */
class FingerprintTest {

    private static final LocalDate DATE = LocalDate.of(2026, 11, 5);
    private static final BigDecimal AMOUNT = new BigDecimal("-23.45");
    private static final String DESCRIPTION = "REWE MARKT GMBH";

    private static String fingerprint(LocalDate date, String amount, String description, int occurrence) {
        return Fingerprint.of(date, new BigDecimal(amount), description, occurrence);
    }

    @Test
    void sameInputAlwaysGivesSameFingerprint() {
        assertThat(Fingerprint.of(DATE, AMOUNT, DESCRIPTION, 1))
                .isEqualTo(Fingerprint.of(DATE, AMOUNT, DESCRIPTION, 1));
    }

    @Test
    void fingerprintIs64LowercaseHexCharacters() {
        // Must fit the VARCHAR(64) column in V1.
        assertThat(Fingerprint.of(DATE, AMOUNT, DESCRIPTION, 1)).matches("[0-9a-f]{64}");
    }

    @Test
    void knownInputGivesKnownFingerprint() {
        // A "golden value", calculated independently with: printf '%s' '2026-11-05|-23.45|REWE MARKT GMBH|1' | shasum -a 256
        // If someone changes the algorithm, this fails, before duplicates start slipping through.
        assertThat(Fingerprint.of(DATE, AMOUNT, DESCRIPTION, 1))
                .isEqualTo("397f296a9975852475acfa3c2e5c92eb38e3732bce40eeacc9bac532b57085f2");
    }

    @Test
    void ignoresDifferencesInSpacesAndCase() {
        String messy = "  rewe \u00A0 Markt   gmbh ";  // extra spaces, a non-breaking space, mixed case
        assertThat(fingerprint(DATE, "-23.45", messy, 1))
                .isEqualTo(fingerprint(DATE, "-23.45", DESCRIPTION, 1));
    }

    @Test
    void sameAmountWrittenDifferentlyGivesSameFingerprint() {
        assertThat(fingerprint(DATE, "-23.5", DESCRIPTION, 1))
                .isEqualTo(fingerprint(DATE, "-23.50", DESCRIPTION, 1));
    }

    @Test
    void secondIdenticalLineGetsDifferentFingerprint() {
        // Two real coffees, same day, same price: both must be stored.
        assertThat(fingerprint(DATE, "-3.20", "CAFE", 1))
                .isNotEqualTo(fingerprint(DATE, "-3.20", "CAFE", 2));
    }

    // Like TestNG's @DataProvider: one test method, run once per row.
    // Each row changes exactly ONE field compared to the original line.
    @ParameterizedTest(name = "{3}")
    @CsvSource({
            "2026-11-06, -23.45, REWE MARKT GMBH, different date",
            "2026-11-05, -23.46, REWE MARKT GMBH, different amount (1 cent)",
            "2026-11-05,  23.45, REWE MARKT GMBH, different sign (refund vs payment)",
            "2026-11-05, -23.45, LIDL,            different description"
    })
    void anyChangedFieldGivesDifferentFingerprint(LocalDate date, String amount, String description,
                                                  String scenario) {
        assertThat(fingerprint(date, amount, description, 1))
                .as(scenario)
                .isNotEqualTo(Fingerprint.of(DATE, AMOUNT, DESCRIPTION, 1));
    }

    @Test
    void rejectsAmountWithMoreThanTwoDecimals() {
        // 23.456 on a statement means the parser misread something: fail loudly, don't round.
        assertThatThrownBy(() -> fingerprint(DATE, "-23.456", DESCRIPTION, 1))
                .isInstanceOf(ArithmeticException.class);
    }
}