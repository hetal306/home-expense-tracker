package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.category.RulePatternGuesser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which part of a description becomes the rule text. All descriptions are made up.
 */
class RulePatternGuesserTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // Sparkasse: the booking type is skipped
            "Kartenzahlung Bäckerei Muster 2026-02-05T08:00 Debitk.1   | BÄCKEREI MUSTER",
            "Überweisung online Vermieter GmbH Miete September         | VERMIETER GMBH",
            "GutschriftÜberweisung Max Freund Essen                    | MAX FREUND",
            "Lohn, Gehalt, Rente Arbeitgeber GmbH LOHN / GEHALT 09/26  | ARBEITGEBER GMBH",
            "Kartenzahlung EDEKA//MUSTERSTADT/DE 2026-02-05T08:00      | EDEKA",
            // credit card: no booking type
            "BUCHHANDLUNG MUSTER Musterstadt                           | BUCHHANDLUNG MUSTER",
            "SHOP XY - INR -500,00 (KURS 100,0000) www.shop.example    | SHOP XY",
            "PAYPAL *MUSTERSHOP 00000000000                            | PAYPAL *MUSTERSHOP",
            "1&1 Telecom GmbH 000000000                                | 1&1 TELECOM",
            // one word is enough when a number or "siehe" follows
            "NETFLIX 000-000-000                                       | NETFLIX",
            "Entgeltabrechnung siehe Anlage Nr. 2                      | ENTGELTABRECHNUNG",
            "EINZAHLUNG                                                | EINZAHLUNG"
    })
    void guessesTheShopOrPayee(String description, String expected) {
        assertThat(RulePatternGuesser.guess(description)).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Kartenzahlung",                            // would match every card payment
            "Kartenzahlung 2026-02-05T08:00 Debitk.1",
            "Überweisung online DATUM 02.09.2026, 10.00 UHR",
            "Lastschrift PayPal Europe S.a.r.l.",       // would match every PayPal purchase
            "XY 000000",                                // too short
            ""
    })
    void makesNoGuessWhenNothingNamesAShop(String description) {
        assertThat(RulePatternGuesser.guess(description)).isEmpty();
    }

    @Test
    void cutsAVeryLongNameToTheColumnLength() {
        assertThat(RulePatternGuesser.guess("A".repeat(150)).orElseThrow()).hasSize(100);
    }
}
