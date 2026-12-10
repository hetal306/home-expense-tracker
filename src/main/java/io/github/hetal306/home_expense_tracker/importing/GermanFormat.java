package io.github.hetal306.home_expense_tracker.importing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Date and amount formats used on German statements, shared by all parsers.
 */
final class GermanFormat {

    // A date like 15.09.2026 (one regex group).
    static final String DATE = "(\\d{2}\\.\\d{2}\\.\\d{4})";
    // An amount like 12,34 or -1.000,00: minus in front, dots for thousands, comma, 2 decimals (one group).
    static final String AMOUNT = "(-?\\d{1,3}(?:\\.\\d{3})*,\\d{2})";

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private GermanFormat() {
    }

    /** "15.09.2026" -> 2026-09-15 */
    static LocalDate parseDate(String text) {
        return LocalDate.parse(text, DATE_FORMAT);
    }

    /** "1.234,56" -> 1234.56, "-5,00" -> -5.00 */
    static BigDecimal parseAmount(String text) {
        return new BigDecimal(text.replace(".", "").replace(",", "."));
    }
}
