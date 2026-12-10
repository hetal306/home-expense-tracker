package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.importing.BalanceCheck;
import io.github.hetal306.home_expense_tracker.importing.ParsedStatement;
import io.github.hetal306.home_expense_tracker.importing.ParsedTransaction;
import io.github.hetal306.home_expense_tracker.importing.SparkasseStatementParser;
import io.github.hetal306.home_expense_tracker.importing.StatementParseException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SparkasseStatementParserTest {

    // A MADE-UP Kontoauszug in the shape PDFBox produces, including its untidy spacing.
    // It contains all three traps found in the real PDF: a page break inside the table,
    // a date split by PDFBox, and look-alike lines after the closing balance.
    // All names, amounts, numbers, dates and times are invented; only the line SHAPES are real.
    // It adds up: 1.000,00 - 700,00 + 12,00 + 2.500,00 + 0,00 - 8,00 = 2.804,00
    private static final List<String> STATEMENT = List.of(
            "S Sparkasse",
            "Sparkasse Musterstadt",
            "Herrn",
            "Max Mustermann Ihr Ansprechpartner:",
            "1. Oktober 2026",
            "Kontoauszug 10/2026 Seite 1 von 3",
            "Giro Musterkonto 0000000000, DE00 0000 0000 0000 0000 00",
            "Datum Erläuterung Betrag EUR",
            "Kontostand am 01.09.2026, Auszug Nr.   7            1.000,00",
            "03.09.2026 Überweisung online              -700,00",
            "Vermieter GmbH Miete September DATUM 02.09.2026, 10.00",
            "UHR -000000001-20260902100000",
            "15.09.2026 GutschriftÜberweisung                12,00",
            "Max Freund Essen",
            // ---- page break: footer of page 1, header of page 2 ----
            "Sparkasse Musterstadt",
            "Musterstraße 99 Beispielweg 1",
            "Amtsgericht Musterstadt, HR A 0000 USt-IdNr. DE000000000 Sparkassen-Finanzgruppe",
            "S Sparkasse",
            "Kontoauszug 10/2026 Seite 2 von 3",
            "Giro Musterkonto 0000000000, DE00 0000 0000 0000 0000 00,  Max Mustermann",
            "Datum Erläuterung Betrag EUR",
            // ---- page 2 ----
            "25.09.2026 Lohn, Gehalt, Rente             2.500,00",
            "Arbeitgeber GmbH LOHN / GEHALT 09/26",
            "01.10.2026 Pflichtinformation / Wert: 30.09.2026                 0,00",
            "siehe Anlage Nr. 1",
            " 0 1.10.2026 Entgeltabrechnung                -8,00",   // the PDFBox split-date glitch
            "siehe Anlage Nr. 2",
            "Kontostand am 01.10.2026 um 06:15 Uhr            2.804,00",
            "Anzahl Anlagen 2",
            // ---- attachments: look-alike lines that must NOT be read ----
            "Rechnungsabschluss: Anlage     1",
            "Kontostand in EUR am 30.09.2026                                2.812,00 +",
            "Entgelte vom 31.08.2026 bis 30.09.2026      8,00-",
            "01.10.2026 Nachtrag aus Anlage 99,99");   // made-up trap: looks like a transaction

    private final SparkasseStatementParser parser = new SparkasseStatementParser();

    @Test
    void supportsASparkasseStatement() {
        assertThat(parser.supports(STATEMENT)).isTrue();
    }

    @Test
    void doesNotSupportTheCreditCardBill() {
        List<String> creditCardBill = List.of(
                "Advanzia Bank S.A., Postfach 0000, D-00000 Musterstadt",
                "Abrechnung vom 02.10.2026 bis 01.11.2026 Rechnung vom 01.11.2026",
                "ALTER SALDO 1.000,00");

        assertThat(parser.supports(creditCardBill)).isFalse();
    }

    @Test
    void readsPeriodAndBalancesWithoutFlippingTheSign() {
        ParsedStatement statement = parser.parse(STATEMENT);

        assertThat(statement.periodStart()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(statement.periodEnd()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(statement.openingBalance()).isEqualByComparingTo("1000.00");
        assertThat(statement.closingBalance()).isEqualByComparingTo("2804.00");
    }

    @Test
    void readsAllTransactionsInOrder() {
        List<ParsedTransaction> transactions = parser.parse(STATEMENT).transactions();

        // extracting(...) pulls one value out of each element, like map() in streams.
        // toPlainString() turns the BigDecimal into text, so "-700.00" is compared exactly.
        assertThat(transactions)
                .extracting(t -> t.amount().toPlainString())
                .containsExactly("-700.00", "12.00", "2500.00", "0.00", "-8.00");
    }

    @Test
    void joinsMultiLineDescriptions() {
        ParsedTransaction rent = parser.parse(STATEMENT).transactions().get(0);

        assertThat(rent.description()).isEqualTo(
                "Überweisung online Vermieter GmbH Miete September DATUM 02.09.2026, 10.00 "
                        + "UHR -000000001-20260902100000");
    }

    @Test
    void pageBreakIsNotGluedOntoTheDescription() {
        // The last transaction on page 1 must NOT get the footer/header lines of the page break.
        ParsedTransaction lastOnPageOne = parser.parse(STATEMENT).transactions().get(1);

        assertThat(lastOnPageOne.description()).isEqualTo("GutschriftÜberweisung Max Freund Essen");
    }

    @Test
    void repairsADateThatPdfBoxSplit() {
        ParsedTransaction fee = parser.parse(STATEMENT).transactions().get(4);

        assertThat(fee.bookingDate()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(fee.amount()).isEqualByComparingTo("-8.00");
        assertThat(fee.description()).isEqualTo("Entgeltabrechnung siehe Anlage Nr. 2");
    }

    @Test
    void stopsReadingAtTheClosingBalance() {
        List<ParsedTransaction> transactions = parser.parse(STATEMENT).transactions();

        // "01.10.2026 Nachtrag aus Anlage 99,99" comes AFTER the closing balance: never a transaction.
        assertThat(transactions).noneMatch(t -> t.description().contains("Nachtrag"));
        // ...and the closing line itself must not be glued onto the last description.
        assertThat(transactions.get(4).description()).doesNotContain("Kontostand");
    }

    @Test
    void parsedStatementPassesTheBalanceCheck() {
        assertThat(BalanceCheck.verify(parser.parse(STATEMENT))).isEqualTo(BalanceCheck.Outcome.PASSED);
    }

    @Test
    void missingOpeningBalanceIsAnError() {
        List<String> withoutOpening = STATEMENT.stream()
                .filter(line -> !line.contains("Auszug Nr."))
                .toList();

        assertThatThrownBy(() -> parser.parse(withoutOpening))
                .isInstanceOf(StatementParseException.class)
                .hasMessageContaining("opening balance");
    }
}
