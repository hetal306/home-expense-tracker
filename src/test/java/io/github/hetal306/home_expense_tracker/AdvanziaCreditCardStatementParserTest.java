package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.importing.AdvanziaCreditCardStatementParser;
import io.github.hetal306.home_expense_tracker.importing.BalanceCheck;
import io.github.hetal306.home_expense_tracker.importing.ParsedStatement;
import io.github.hetal306.home_expense_tracker.importing.ParsedTransaction;
import io.github.hetal306.home_expense_tracker.importing.StatementParseException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdvanziaCreditCardStatementParserTest {

    // A MADE-UP bill in the exact shape PDFBox produces (columns collapsed to single spaces).
    // All names, amounts, rates and dates are invented; only the line SHAPES come from a real bill.
    // It adds up: 1.000,00 + 40,00 - 1.000,00 - 5,00 = 35,00
    private static final List<String> BILL = List.of(
            "RECHNUNG",
            "Wenn unzustellbar zurück an Postfach Deutsche Postanschrift Geschäftssitz",
            "Advanzia Bank S.A., Postfach 0000, D-00000 Musterstadt",
            "MAX MUSTERMANN Advanzia Bank S.A. Advanzia Bank S.A.",
            "Rechnung Gebührenfrei Mastercard Gold (Kreditkartennummer: ************0000)",
            "Abrechnung vom 02.10.2026 bis 01.11.2026 Rechnung vom 01.11.2026",
            "Datum Beschreibung Ort Betrag EUR",
            "ALTER SALDO 1.000,00",
            "08.10.2026 SUPERMARKT MUSTER Musterstadt 40,00",
            "10.10.2026 EINZAHLUNG -1.000,00",
            "15.10.2026 SHOP XY - INR -500,00 (KURS 100,0000) www.shop.example -5,00",
            "01.11.2026 NEUER SALDO 35,00",
            "Mindestbetrag fällig am 20.11.2026 25,00",
            "Kreditlimit Verfügbar Saldo Mindestbetrag Fällig am",
            "1.500,00 EUR 1.465,00 EUR 35,00 EUR 25,00 EUR 20.11.2026");

    private final AdvanziaCreditCardStatementParser parser = new AdvanziaCreditCardStatementParser();

    @Test
    void supportsAnAdvanziaBill() {
        assertThat(parser.supports(BILL)).isTrue();
    }

    @Test
    void doesNotSupportOtherStatements() {
        List<String> otherBank = List.of(
                "Sparkasse Musterstadt",
                "Kontoauszug 11/2026",
                "Kontostand am 31.10.2026 1.234,56 +");

        assertThat(parser.supports(otherBank)).isFalse();
    }

    @Test
    void readsThePeriod() {
        ParsedStatement statement = parser.parse(BILL);

        assertThat(statement.periodStart()).isEqualTo(LocalDate.of(2026, 10, 2));
        assertThat(statement.periodEnd()).isEqualTo(LocalDate.of(2026, 11, 1));
    }

    @Test
    void balancesAreStoredWithOurSign() {
        ParsedStatement statement = parser.parse(BILL);

        // The bill says "1.000,00" = you owe 1000. For us, debt is negative.
        assertThat(statement.openingBalance()).isEqualByComparingTo("-1000.00");
        assertThat(statement.closingBalance()).isEqualByComparingTo("-35.00");
    }

    @Test
    void readsTransactionsInOrderWithOurSign() {
        List<ParsedTransaction> transactions = parser.parse(BILL).transactions();

        // 3, not 4 or 5: NEUER SALDO and the Mindestbetrag line are NOT transactions.
        assertThat(transactions).hasSize(3);

        ParsedTransaction shopping = transactions.get(0);
        assertThat(shopping.bookingDate()).isEqualTo(LocalDate.of(2026, 10, 8));
        assertThat(shopping.description()).isEqualTo("SUPERMARKT MUSTER Musterstadt");
        assertThat(shopping.amount()).isEqualByComparingTo("-40.00");   // spending = money out

        ParsedTransaction payment = transactions.get(1);
        assertThat(payment.description()).isEqualTo("EINZAHLUNG");
        assertThat(payment.amount()).isEqualByComparingTo("1000.00");   // also tests the thousands dot

        ParsedTransaction refund = transactions.get(2);
        // The foreign currency part stays inside the description, and its "-500,00"
        // must NOT be mistaken for the EUR amount.
        assertThat(refund.description()).isEqualTo("SHOP XY - INR -500,00 (KURS 100,0000) www.shop.example");
        assertThat(refund.amount()).isEqualByComparingTo("5.00");       // refund = money in
    }

    @Test
    void parsedBillPassesTheBalanceCheck() {
        assertThat(BalanceCheck.verify(parser.parse(BILL))).isEqualTo(BalanceCheck.Outcome.PASSED);
    }

    @Test
    void missingClosingBalanceIsAnError() {
        // Simulates a cut-off or changed PDF: same bill without the NEUER SALDO line.
        List<String> cutOff = BILL.stream()
                .filter(line -> !line.contains("NEUER SALDO"))
                .toList();

        assertThatThrownBy(() -> parser.parse(cutOff))
                .isInstanceOf(StatementParseException.class)
                .hasMessageContaining("NEUER SALDO");
    }
}