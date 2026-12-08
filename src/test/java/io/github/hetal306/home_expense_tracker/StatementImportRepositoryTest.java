package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.importing.ImportStatus;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "logging.level.org.hibernate.SQL=debug")
@Import(TestcontainersConfiguration.class)
@Transactional
class StatementImportRepositoryTest {

    @Autowired
    StatementImportRepository importRepository;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    EntityManager entityManager;

    private Account account;

    // Runs before EACH test, inside the same transaction, so it's rolled back too.
    // Every import needs an account, so we create one here instead of repeating it in every test.
    @BeforeEach
    void createAccount() {
        account = accountRepository.save(
                new Account("Sparkasse Giro", AccountType.CHECKING, "Sparkasse", "EUR"));
    }

    @Test
    void newImportIsPendingAndLinkedToItsAccount() {
        StatementImport saved = importRepository.save(
                new StatementImport(account, "2026-11.pdf", "hash-1"));

        entityManager.flush();
        entityManager.clear();  // force a real read from the DB (see Step 1.2)

        StatementImport loaded = importRepository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getStatus()).isEqualTo(ImportStatus.PENDING);
        assertThat(loaded.getAccount().getId()).isEqualTo(account.getId());
        assertThat(loaded.getImportedAt()).isNotNull();
        assertThat(loaded.getPeriodStart()).isNull();  // not parsed yet
    }

    @Test
    void rejectsTheSameFileTwice() {
        importRepository.saveAndFlush(new StatementImport(account, "2026-11.pdf", "hash-1"));

        // Same hash = same file bytes, even if it was renamed. UNIQUE(file_hash) must reject it.
        assertThatThrownBy(() -> importRepository.saveAndFlush(
                new StatementImport(account, "renamed-copy.pdf", "hash-1")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storesBalancesWhenCompleted() {
        StatementImport statementImport = importRepository.save(
                new StatementImport(account, "2026-11.pdf", "hash-1"));

        statementImport.markCompleted(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                new BigDecimal("1500.00"), new BigDecimal("1234.5"));
        // Note: no save() here! Hibernate notices the object changed and sends an UPDATE on flush.
        // This is called "dirty checking". Look for the UPDATE in the SQL log.

        entityManager.flush();
        entityManager.clear();

        StatementImport loaded = importRepository.findById(statementImport.getId()).orElseThrow();

        assertThat(loaded.getStatus()).isEqualTo(ImportStatus.COMPLETED);
        assertThat(loaded.getPeriodEnd()).isEqualTo(LocalDate.of(2026, 11, 30));
        // isEqualByComparingTo, NOT isEqualTo: for BigDecimal, equals() also compares the scale,
        // so 1234.5 is not "equal" to 1234.50. The DB returns 1234.50 (NUMERIC(12,2)).
        assertThat(loaded.getClosingBalance()).isEqualByComparingTo("1234.5");
    }

    @Test
    void rejectsPeriodThatEndsBeforeItStarts() {
        StatementImport statementImport = new StatementImport(account, "2026-11.pdf", "hash-1");
        statementImport.markCompleted(
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1),  // end before start!
                new BigDecimal("1500.00"), new BigDecimal("1234.50"));

        // CHECK (period_end >= period_start) from V1 must reject it.
        assertThatThrownBy(() -> importRepository.saveAndFlush(statementImport))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}