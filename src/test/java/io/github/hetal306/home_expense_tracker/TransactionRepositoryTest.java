package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "logging.level.org.hibernate.SQL=debug")
@Import(TestcontainersConfiguration.class)
@Transactional
class TransactionRepositoryTest {

    @Autowired
    TransactionRepository transactionRepository;
    @Autowired
    StatementImportRepository importRepository;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    EntityManager entityManager;

    // Two accounts, each with one uploaded PDF.
    private Account giro;
    private StatementImport giroImport;
    private StatementImport cardImport;

    @BeforeEach
    void createAccountsAndImports() {
        giro = accountRepository.save(
                new Account("Sparkasse Giro", AccountType.CHECKING, "Sparkasse", "EUR"));
        Account card = accountRepository.save(
                new Account("Credit Card", AccountType.CREDIT_CARD, "Test Bank", "EUR"));

        giroImport = importRepository.save(new StatementImport(giro, "giro-2026-11.pdf", "hash-giro"));
        cardImport = importRepository.save(new StatementImport(card, "card-2026-11.pdf", "hash-card"));
    }

    /**
     * Small helper so each test reads like a list of statement lines.
     */
    private Transaction transaction(StatementImport from, LocalDate date, String amount,
                                    String description, String fingerprint) {
        return new Transaction(from, date, new BigDecimal(amount), "EUR", description, fingerprint);
    }

    @Test
    void savesTransactionLinkedToItsImportAndAccount() {
        Transaction saved = transactionRepository.save(transaction(
                giroImport, LocalDate.of(2026, 11, 5), "-23.45", "REWE MARKT GMBH", "fp-1"));

        entityManager.flush();
        entityManager.clear();

        Transaction loaded = transactionRepository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getAmount()).isEqualByComparingTo("-23.45");
        assertThat(loaded.getDescription()).isEqualTo("REWE MARKT GMBH");
        assertThat(loaded.getStatementImport().getId()).isEqualTo(giroImport.getId());
        // The account was taken from the import, not passed in:
        assertThat(loaded.getAccount().getId()).isEqualTo(giro.getId());
    }

    @Test
    void rejectsSameFingerprintTwiceOnSameAccount() {
        transactionRepository.saveAndFlush(transaction(
                giroImport, LocalDate.of(2026, 11, 5), "-23.45", "REWE MARKT GMBH", "fp-1"));

        // Same line again (e.g. it appears in two overlapping PDFs) -> UNIQUE(account_id, fingerprint)
        assertThatThrownBy(() -> transactionRepository.saveAndFlush(transaction(
                giroImport, LocalDate.of(2026, 11, 5), "-23.45", "REWE MARKT GMBH", "fp-1")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsSameFingerprintOnDifferentAccounts() {
        // Same Netflix charge on two different accounts is NOT a duplicate.
        // This proves the UNIQUE rule is per account, not across the whole table.
        transactionRepository.saveAndFlush(transaction(
                giroImport, LocalDate.of(2026, 11, 5), "-12.99", "NETFLIX", "fp-1"));
        transactionRepository.saveAndFlush(transaction(
                cardImport, LocalDate.of(2026, 11, 5), "-12.99", "NETFLIX", "fp-1"));

        assertThat(transactionRepository.count()).isEqualTo(2);
    }

    @Test
    void findsOneMonthForOneAccountInDateOrder() {
        // Boundary values: the day before, the first day, the middle, the last day, the day after.
        // Saved deliberately out of order, so the test also proves the sorting.
        transactionRepository.saveAll(List.of(
                transaction(giroImport, LocalDate.of(2026, 10, 31), "-5.00", "31 Oct (outside)", "fp-a"),
                transaction(giroImport, LocalDate.of(2026, 11, 15), "-20.00", "15 Nov", "fp-b"),
                transaction(giroImport, LocalDate.of(2026, 11, 1), "-10.00", "1 Nov", "fp-c"),
                transaction(giroImport, LocalDate.of(2026, 11, 30), "-30.00", "30 Nov", "fp-d"),
                transaction(giroImport, LocalDate.of(2026, 12, 1), "-40.00", "1 Dec (outside)", "fp-e"),
                transaction(cardImport, LocalDate.of(2026, 11, 10), "-99.00", "card, other account", "fp-f")));

        entityManager.flush();
        entityManager.clear();

        List<Transaction> november = transactionRepository
                .findByAccountIdAndBookingDateBetweenOrderByBookingDateAscIdAsc(
                        giro.getId(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        // containsExactly checks the elements AND their order.
        assertThat(november)
                .extracting(Transaction::getDescription)
                .containsExactly("1 Nov", "15 Nov", "30 Nov");
    }
}