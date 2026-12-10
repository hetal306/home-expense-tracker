package io.github.hetal306.home_expense_tracker.importing;

import java.util.List;

/**
 * The common "plug" every bank's statement parser fits into.
 * Later: SparkasseStatementParser, CreditCardStatementParser, HdfcStatementParser...
 * <p>
 * Parsers work on text lines, not PDF files, so they can be unit-tested with plain strings.
 */
public interface StatementParser {

    /**
     * Can this parser read this statement? E.g. "the header mentions Sparkasse".
     */
    boolean supports(List<String> lines);

    /**
     * Turn the text lines into dates, amounts and balances.
     */
    ParsedStatement parse(List<String> lines);

    /**
     * The account every statement of this kind belongs to, e.g. "Sparkasse Giro".
     */
    AccountDetails account();
}