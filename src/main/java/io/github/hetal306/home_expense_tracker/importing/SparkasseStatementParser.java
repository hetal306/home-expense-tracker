package io.github.hetal306.home_expense_tracker.importing;

import io.github.hetal306.home_expense_tracker.account.AccountType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.github.hetal306.home_expense_tracker.importing.GermanFormat.AMOUNT;
import static io.github.hetal306.home_expense_tracker.importing.GermanFormat.DATE;
import static io.github.hetal306.home_expense_tracker.importing.GermanFormat.parseAmount;
import static io.github.hetal306.home_expense_tracker.importing.GermanFormat.parseDate;

/**
 * Reads the official Sparkasse "Kontoauszug" (from the online-banking Postfach).
 *
 * Input: text lines as PdfTextExtractor (PDFBox) gives them, e.g.:
 *   Kontostand am 01.09.2026, Auszug Nr.   7            1.000,00
 *   03.09.2026 Überweisung online              -700,00
 *   Vermieter GmbH Miete September
 *   Kontostand am 01.10.2026 um 06:15 Uhr            2.804,00
 *   (all values made up)
 *
 * One transaction spans several lines: the line with date + booking type + amount,
 * then the description lines below it, until the next transaction starts.
 *
 * Amounts are already in OUR sign (minus = money out), so unlike the credit card bill, no flipping.
 */
@Component
public class SparkasseStatementParser implements StatementParser {

    // All patterns work on NORMALISED lines (single spaces, see normalise()).
    // "Kontoauszug 10/2026 Seite 1 von 3": only used to recognise the document.
    private static final Pattern STATEMENT_TITLE =
            Pattern.compile("Kontoauszug \\d{1,2}/\\d{4} Seite \\d+ von \\d+");
    // Group 1 = date, group 2 = amount. "\\." is a real dot, "\\d+" one or more digits.
    private static final Pattern OPENING =
            Pattern.compile("Kontostand am " + DATE + ", Auszug Nr\\. \\d+ " + AMOUNT);
    private static final Pattern CLOSING =
            Pattern.compile("Kontostand am " + DATE + " um \\d{2}:\\d{2} Uhr " + AMOUNT);
    // Group 1 = date, group 2 = booking type ("Lastschrift", "Überweisung online"...), group 3 = amount.
    private static final Pattern TRANSACTION = Pattern.compile(DATE + " (.+) " + AMOUNT);

    // PDFBox sometimes splits the first two digits of a date: "0 1.10.2026 Entgeltabrechnung -8,00".
    // Group 1 = the lonely first digit, group 2 = the rest of the date (+ the space after it).
    private static final Pattern SPLIT_DATE = Pattern.compile("^(\\d) (\\d\\.\\d{2}\\.\\d{4} )");

    // A page break inside the table: the footer starts with "Sparkasse <name>",
    // and the next page's table starts after this heading.
    private static final String PAGE_FOOTER_START = "Sparkasse ";
    private static final String TABLE_HEADING = "Datum Erläuterung Betrag EUR";

    // Every Kontoauszug this parser reads belongs to this account (created on the first upload).
    private static final AccountDetails ACCOUNT =
            new AccountDetails("Sparkasse Giro", AccountType.CHECKING, "Sparkasse", "EUR");

    @Override
    public AccountDetails account() {
        return ACCOUNT;
    }

    @Override
    public boolean supports(List<String> lines) {
        boolean mentionsSparkasse = lines.stream().anyMatch(line -> line.contains("Sparkasse"));
        boolean hasStatementTitle = lines.stream()
                .anyMatch(line -> STATEMENT_TITLE.matcher(normalise(line)).matches());
        return mentionsSparkasse && hasStatementTitle;
    }

    @Override
    public ParsedStatement parse(List<String> lines) {
        LocalDate periodStart = null;
        LocalDate periodEnd = null;
        BigDecimal opening = null;
        BigDecimal closing = null;
        List<ParsedTransaction> transactions = new ArrayList<>();

        PendingTransaction current = null;  // the transaction whose description lines we're collecting
        boolean inPageBreak = false;         // true between a page footer and the next table heading

        for (String rawLine : lines) {
            String line = normalise(rawLine);
            Matcher openingLine = OPENING.matcher(line);
            Matcher closingLine = CLOSING.matcher(line);
            Matcher transactionLine = TRANSACTION.matcher(line);

            if (opening == null) {
                // Everything before the opening balance (address, title, heading) is ignored.
                if (openingLine.matches()) {
                    periodStart = parseDate(openingLine.group(1));
                    opening = parseAmount(openingLine.group(2));
                }

            } else if (closingLine.matches()) {
                periodEnd = parseDate(closingLine.group(1));
                closing = parseAmount(closingLine.group(2));
                if (current != null) {
                    transactions.add(current.toParsed());  // the last transaction is complete now
                }
                // STOP: the pages after this (Rechnungsabschluss, Entgeltabschluss) contain
                // look-alike lines such as "Kontostand in EUR am ..." that must never be read.
                break;

            } else if (transactionLine.matches()) {
                if (current != null) {
                    transactions.add(current.toParsed());  // a new one starts = the previous one is complete
                }
                current = new PendingTransaction(
                        parseDate(transactionLine.group(1)),
                        parseAmount(transactionLine.group(3)),
                        transactionLine.group(2));
                inPageBreak = false;

            } else if (line.startsWith(PAGE_FOOTER_START)) {
                // Known limitation: a description line that itself starts with "Sparkasse "
                // (e.g. a transfer to another Sparkasse) would be cut off here. Only the description
                // gets shorter; amounts and dates are unaffected, so the balance check still holds.
                inPageBreak = true;

            } else if (line.equals(TABLE_HEADING)) {
                inPageBreak = false;

            } else if (current != null && !inPageBreak) {
                current.addDescriptionLine(line);
            }
        }

        if (opening == null) {
            throw new StatementParseException(
                    "Sparkasse statement: opening balance 'Kontostand am ..., Auszug Nr. ...' not found.");
        }
        if (closing == null) {
            throw new StatementParseException(
                    "Sparkasse statement: closing balance 'Kontostand am ... um ... Uhr' not found.");
        }
        // List.copyOf = an unmodifiable copy, so nobody can change the parsed result later by accident.
        return new ParsedStatement(periodStart, periodEnd, opening, closing, List.copyOf(transactions));
    }

    /**
     * Makes PDFBox output predictable before we match it:
     * 1. strip() removes spaces at both ends (PDFBox sometimes adds a leading space)
     * 2. runs of spaces become one space ("Auszug Nr.   7      1.000,00" -> "Auszug Nr. 7 1.000,00")
     * 3. a split date is repaired ("0 1.10.2026 ..." -> "01.10.2026 ...")
     */
    private static String normalise(String line) {
        String singleSpaced = line.strip().replaceAll("\\s+", " ");
        // "$1$2" = group 1 directly followed by group 2, i.e. the same text without the space.
        return SPLIT_DATE.matcher(singleSpaced).replaceFirst("$1$2");
    }

    /**
     * A transaction whose description may still grow, because its next lines haven't been read yet.
     * "private static" nested class: a helper only this parser uses.
     */
    private static final class PendingTransaction {
        private final LocalDate bookingDate;
        private final BigDecimal amount;
        private final StringBuilder description;  // StringBuilder: a String we can keep appending to

        PendingTransaction(LocalDate bookingDate, BigDecimal amount, String bookingType) {
            this.bookingDate = bookingDate;
            this.amount = amount;
            this.description = new StringBuilder(bookingType);
        }

        void addDescriptionLine(String line) {
            description.append(' ').append(line);
        }

        ParsedTransaction toParsed() {
            return new ParsedTransaction(bookingDate, amount, description.toString());
        }
    }
}
