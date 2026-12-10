package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Date and amount formats used on German statements, shared by all parsers.
 *
 * No "public" on the class: it's package-private, so only classes in the "importing"
 * package (our parsers) can use it. It's a helper, not part of the app's API.
 */
final class GermanFormat {

    // Regex building blocks. Each (...) is a "group" a parser can read out.
    // A date like 15.09.2026. In a regex "." means "any character", so a real dot is written \\.
    static final String DATE = "(\\d{2}\\.\\d{2}\\.\\d{4})";
    // An amount like 12,34 or -1.000,00: optional minus, 1–3 digits,
    // then any number of ".000" groups, then a comma and exactly 2 decimals.
    static final String AMOUNT = "(-?\\d{1,3}(?:\\.\\d{3})*,\\d{2})";

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private GermanFormat() {
        // utility class: only static members, nobody should create an instance
    }

    /** "15.09.2026" -> 2026-09-15 */
    static LocalDate parseDate(String text) {
        return LocalDate.parse(text, DATE_FORMAT);
    }

    /** "1.234,56" -> 1234.56, "-5,00" -> -5.00. Drop the thousands dots, then turn the comma into a dot. */
    static BigDecimal parseAmount(String text) {
        return new BigDecimal(text.replace(".", "").replace(",", "."));
    }
}
