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

@SpringBootTest(properties = "logging.level.org.hibernate.SQL=debug")
@Import(TestcontainersConfiguration.class)
@Transactional
class AccountRepositoryTest {

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    EntityManager entityManager;

    @Test
    void savesAndLoadsAnAccount() {
        Account saved = accountRepository.save(
                new Account("Sparkasse Giro", AccountType.CHECKING, "Sparkasse", "EUR"));

        entityManager.flush();
        entityManager.clear();  // read back from the database, not from Hibernate's cache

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