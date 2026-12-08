package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.TestcontainersConfiguration;
import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Print every SQL statement Hibernate sends: this is the "manual equivalent" of save()/find().
@SpringBootTest(properties = "logging.level.org.hibernate.SQL=debug")
@Import(TestcontainersConfiguration.class)  // real Postgres 17 in Docker, with V1 applied by Flyway
@Transactional  // each test is rolled back at the end, so tests can't affect each other
class AccountRepositoryTest {

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    EntityManager entityManager;  // used to clear Hibernate's in-memory cache (see below)

    @Test
    void savesAndLoadsAnAccount() {
        Account saved = accountRepository.save(
                new Account("Sparkasse Giro", AccountType.CHECKING, "Sparkasse", "EUR"));

        entityManager.flush();  // send the INSERT to the database NOW
        entityManager.clear();  // forget cached objects, so the next read really hits the DB.
        // Without this, findByName could return the object from memory
        // and we'd be testing Hibernate's cache, not the database.

        Account loaded = accountRepository.findByName("Sparkasse Giro").orElseThrow();

        assertThat(loaded.getId()).isEqualTo(saved.getId());  // NOT isEqualTo(1L): ids have gaps
        assertThat(loaded.getType()).isEqualTo(AccountType.CHECKING);
        assertThat(loaded.getBank()).isEqualTo("Sparkasse");
        assertThat(loaded.getCurrency()).isEqualTo("EUR");
        assertThat(loaded.getCreatedAt()).isNotNull();
    }

    @Test
    void rejectsDuplicateAccountName() {
        accountRepository.saveAndFlush(
                new Account("Duplicate", AccountType.CHECKING, "Bank A", "EUR"));

        // The UNIQUE constraint from V1 must reject a second account with the same name.
        assertThatThrownBy(() -> accountRepository.saveAndFlush(
                new Account("Duplicate", AccountType.CREDIT_CARD, "Bank B", "EUR")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}