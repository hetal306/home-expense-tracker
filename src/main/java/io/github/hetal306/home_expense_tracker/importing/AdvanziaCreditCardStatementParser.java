package io.github.hetal306.home_expense_tracker.importing;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the monthly bill of the Advanzia "Gebührenfrei Mastercard Gold".
 * <p>
 * Input: text lines as PdfTextExtractor (PDFBox) gives them. Columns are collapsed to single spaces:
 * Abrechnung vom 02.10.2026 bis 01.11.2026 Rechnung vom 01.11.2026
 * ALTER SALDO 1.000,00
 * 08.10.2026 SUPERMARKT MUSTER Musterstadt 40,00
 * 01.11.2026 NEUER SALDO 35,00
 *
 * @Component: Spring creates one instance, so the import service (a later step) can get
 * "all StatementParsers" injected and ask each one supports(lines).
 */
@Component
public class AdvanziaCreditCardStatementParser implements StatementParser {

    // Building blocks for the patterns. Each (...) is a "group" we can read out later.
    // A date like 08.10.2026. In a regex "." means "any character", so a real dot is written \\.
    private static final String DATE = "(\\d{2}\\.\\d{2}\\.\\d{4})";
    // A German amount like 40,00 or -1.000,00: optional minus, 1–3 digits,
    // then any number of ".000" groups, then a comma and exactly 2 decimals.
    private static final String AMOUNT = "(-?\\d{1,3}(?:\\.\\d{3})*,\\d{2})";

    // We use matcher.matches(), which means "the WHOLE line must fit the pattern".
    private static final Pattern PERIOD = Pattern.compile("Abrechnung vom " + DATE + " bis " + DATE + ".*");
    private static final Pattern OPENING = Pattern.compile("ALTER SALDO " + AMOUNT);
    private static final Pattern CLOSING = Pattern.compile(DATE + " NEUER SALDO " + AMOUNT);
    // date, then the description (anything, group 2), then the amount at the very end (group 3).
    private static final Pattern TRANSACTION = Pattern.compile(DATE + " (.+) " + AMOUNT);

    private static final DateTimeFormatter GERMAN_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    @Override
    public boolean supports(List<String> lines) {
        // Two independent signs, so a random PDF that mentions "Advanzia" isn't taken by mistake.
        boolean fromAdvanzia = lines.stream().anyMatch(line -> line.contains("Advanzia Bank S.A."));
        boolean hasPeriodLine = lines.stream().anyMatch(line -> PERIOD.matcher(line).matches());
        return fromAdvanzia && hasPeriodLine;
    }

    @Override
    public ParsedStatement parse(List<String> lines) {
        LocalDate periodStart = null;
        LocalDate periodEnd = null;
        BigDecimal opening = null;
        BigDecimal closing = null;
        List<ParsedTransaction> transactions = new ArrayList<>();

        for (String line : lines) {
            Matcher periodLine = PERIOD.matcher(line);
            Matcher openingLine = OPENING.matcher(line);
            Matcher closingLine = CLOSING.matcher(line);
            Matcher transactionLine = TRANSACTION.matcher(line);

            if (periodStart == null && periodLine.matches()) {
                periodStart = germanDate(periodLine.group(1));
                periodEnd = germanDate(periodLine.group(2));

            } else if (opening == null && openingLine.matches()) {
                opening = toOurSign(germanAmount(openingLine.group(1)));

            } else if (opening != null && closingLine.matches()) {
                // ORDER MATTERS: "01.11.2026 NEUER SALDO 35,00" would ALSO match TRANSACTION,
                // so we must check for the closing line first.
                closing = toOurSign(germanAmount(closingLine.group(2)));
                break;  // the table ends here; "Mindestbetrag ..." etc. below is not a transaction

            } else if (opening != null && transactionLine.matches()) {
                transactions.add(new ParsedTransaction(
                        germanDate(transactionLine.group(1)),
                        toOurSign(germanAmount(transactionLine.group(3))),
                        transactionLine.group(2).strip()));
            }
            // Anything else (address, headings, footers) is ignored.
            // If a real transaction line is ignored by mistake, BalanceCheck will catch it.
        }

        if (periodStart == null) {
            throw new StatementParseException("Advanzia bill: line 'Abrechnung vom ... bis ...' not found.");
        }
        if (opening == null) {
            throw new StatementParseException("Advanzia bill: opening balance 'ALTER SALDO' not found.");
        }
        if (closing == null) {
            throw new StatementParseException("Advanzia bill: closing balance 'NEUER SALDO' not found.");
        }
        // List.copyOf = an unmodifiable copy, so nobody can change the parsed result later by accident.
        return new ParsedStatement(periodStart, periodEnd, opening, closing, List.copyOf(transactions));
    }

    private static LocalDate germanDate(String text) {
        return LocalDate.parse(text, GERMAN_DATE);
    }

    /**
     * "1.234,56" -> 1234.56, "-5,00" -> -5.00. Drop the thousands dots, then turn the comma into a dot.
     */
    private static BigDecimal germanAmount(String text) {
        return new BigDecimal(text.replace(".", "").replace(",", "."));
    }

    /**
     * The bill shows the BANK's view: positive = you owe more (spending), negative = payment or refund.
     * Our database stores negative = money out / debt. So every amount and balance is flipped.
     */
    private static BigDecimal toOurSign(BigDecimal billAmount) {
        return billAmount.negate();
    }
}