package io.github.hetal306.home_expense_tracker.importing;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.category.CategorisationService;
import io.github.hetal306.home_expense_tracker.transaction.Fingerprint;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Imports one uploaded PDF statement.
 * <p>
 * The order is: check everything first, write to the database last.
 * <ol>
 *   <li>empty file?                     -> PdfReadException             (400)</li>
 *   <li>same file imported before?      -> DuplicateImportException     (409)</li>
 *   <li>PDF -> text lines               -> PdfReadException             (400)</li>
 *   <li>pick the one matching parser    -> UnsupportedStatementException (422)</li>
 *   <li>parse                           -> StatementParseException      (422)</li>
 *   <li>balance check                   -> BalanceMismatchException     (422)</li>
 *   <li>save account (if new), import, transactions (skipping ones already stored)</li>
 *   <li>run the category rules on everything without a category, older transactions included</li>
 * </ol>
 * The error handler (web/ApiExceptionHandler) turns each exception into the HTTP status shown.
 */
@Service
public class StatementImportService {

    private final PdfTextExtractor pdfTextExtractor;
    private final List<StatementParser> parsers;
    private final AccountRepository accountRepository;
    private final StatementImportRepository importRepository;
    private final TransactionRepository transactionRepository;
    private final CategorisationService categorisationService;

    /**
     * {@code parsers} = every StatementParser bean (today Sparkasse + Advanzia).
     * A new bank = a new parser class, nothing to change here.
     */
    public StatementImportService(PdfTextExtractor pdfTextExtractor,
                                  List<StatementParser> parsers,
                                  AccountRepository accountRepository,
                                  StatementImportRepository importRepository,
                                  TransactionRepository transactionRepository,
                                  CategorisationService categorisationService) {
        this.pdfTextExtractor = pdfTextExtractor;
        this.parsers = parsers;
        this.accountRepository = accountRepository;
        this.importRepository = importRepository;
        this.transactionRepository = transactionRepository;
        this.categorisationService = categorisationService;
    }

    /**
     * All or nothing: if anything fails, nothing is saved, so an import never has only part of its
     * transactions.
     */
    @Transactional
    public ImportResult importStatement(String fileName, byte[] pdfBytes) {
        // ---- 1. Check everything. Nothing is written to the database in this part. ----
        if (pdfBytes.length == 0) {
            throw new PdfReadException("The uploaded file is empty.");
        }

        String fileHash = sha256Hex(pdfBytes);
        // A friendly check before the UNIQUE constraint on imports.file_hash would throw.
        // (Two uploads of the same file at the very same moment could both pass this check;
        //  then the constraint still stops the second one, just with a less friendly error.)
        if (importRepository.existsByFileHash(fileHash)) {
            throw new DuplicateImportException("This exact file was already imported.");
        }

        List<String> lines = pdfTextExtractor.extractLines(pdfBytes);
        StatementParser parser = findParser(lines);
        ParsedStatement statement = parser.parse(lines);
        BalanceCheck.Outcome balanceCheck = BalanceCheck.verify(statement);

        // ---- 2. All checks passed: write to the database. ----
        Account account = findOrCreateAccount(parser.account());

        StatementImport statementImport = new StatementImport(account, shorten(fileName), fileHash);
        statementImport.markCompleted(statement.periodStart(), statement.periodEnd(),
                statement.openingBalance(), statement.closingBalance());
        importRepository.save(statementImport);

        List<Transaction> imported = new ArrayList<>();
        int skipped = 0;
        // Occurrence counting: two coffees for 4,00 at the same bakery on the same day are two
        // identical lines, but two real payments. The first gets occurrence 1, the second 2,
        // so their fingerprints differ and both are kept.
        // Key = the fingerprint with occurrence 1 (it already normalises date/amount/text for us).
        Map<String, Integer> seenInThisStatement = new HashMap<>();

        for (ParsedTransaction parsed : statement.transactions()) {
            String key = Fingerprint.of(parsed.bookingDate(), parsed.amount(), parsed.description(), 1);
            int occurrence = seenInThisStatement.merge(key, 1, Integer::sum);
            String fingerprint = Fingerprint.of(
                    parsed.bookingDate(), parsed.amount(), parsed.description(), occurrence);

            // Already stored from an earlier statement of this account (e.g. the same month
            // downloaded again as a new file)? Then skip it instead of storing it twice.
            if (transactionRepository.existsByAccountIdAndFingerprint(account.getId(), fingerprint)) {
                skipped++;
                continue;
            }
            imported.add(transactionRepository.save(new Transaction(statementImport, parsed.bookingDate(),
                    parsed.amount(), account.getCurrency(), parsed.description(), fingerprint)));
        }

        int categorisedInTotal = categorisationService.categoriseUncategorised();
        int categorised = (int) imported.stream()
                .filter(transaction -> transaction.getCategory() != null)
                .count();

        return new ImportResult(statementImport.getId(), account.getId(), account.getName(),
                statementImport.getFileName(), statement.periodStart(), statement.periodEnd(),
                statement.openingBalance(), statement.closingBalance(),
                imported.size(), skipped, categorised, categorisedInTotal - categorised, balanceCheck);
    }

    /**
     * Exactly one parser must recognise the statement.
     */
    private StatementParser findParser(List<String> lines) {
        List<StatementParser> matching = parsers.stream()
                .filter(parser -> parser.supports(lines))
                .toList();

        if (matching.isEmpty()) {
            String supported = parsers.stream()
                    .map(parser -> parser.account().name())
                    .sorted()
                    .collect(Collectors.joining(", "));
            throw new UnsupportedStatementException(
                    "This PDF is not a statement layout we can read. Supported accounts: " + supported + ".");
        }
        if (matching.size() > 1) {
            // Not the user's fault: two of OUR parsers claim the same file. A bug -> 500.
            throw new IllegalStateException("More than one parser supports this statement: " + matching);
        }
        return matching.getFirst();
    }

    /**
     * First upload for this account creates it; later uploads find it by its (unique) name.
     */
    private Account findOrCreateAccount(AccountDetails details) {
        return accountRepository.findByName(details.name())
                .orElseGet(() -> accountRepository.save(
                        new Account(details.name(), details.type(), details.bank(), details.currency())));
    }

    /**
     * imports.file_name is VARCHAR(255). A missing name gets a placeholder, a very long one is cut.
     */
    private static String shorten(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "unnamed.pdf";
        }
        return fileName.length() <= 255 ? fileName : fileName.substring(0, 255);
    }

    /**
     * SHA-256 of the file bytes as 64 hex characters. Same bytes = same hash, so it identifies the file.
     */
    private static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
