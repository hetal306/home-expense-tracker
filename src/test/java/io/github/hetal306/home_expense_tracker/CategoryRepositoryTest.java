package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountRepository;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.category.CategoryKind;
import io.github.hetal306.home_expense_tracker.category.CategoryRepository;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.importing.StatementImportRepository;
import io.github.hetal306.home_expense_tracker.transaction.Fingerprint;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import io.github.hetal306.home_expense_tracker.transaction.TransactionRepository;
import jakarta.persistence.EntityManager;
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
class CategoryRepositoryTest {

    @Autowired
    CategoryRepository categoryRepository;
    @Autowired
    AccountRepository accountRepository;
    @Autowired
    StatementImportRepository importRepository;
    @Autowired
    TransactionRepository transactionRepository;
    @Autowired
    EntityManager entityManager;

    // ---------------------------------------------------------------- default categories from V2

    @Test
    void migrationInsertsTheDefaultCategories() {
        assertThat(categoryRepository.findAll())
                .extracting(Category::getName)
                .hasSize(16)
                .contains("Groceries", "Rent", "Bank fees", "Salary", "Own transfer");
    }

    @Test
    void onlySalaryAndOtherIncomeAreIncome() {
        assertThat(namesOfKind(CategoryKind.INCOME)).containsExactlyInAnyOrder("Salary", "Other income");
    }

    @Test
    void ownTransferIsTheOnlyTransferCategory() {
        // Must stay out of the monthly summary: a credit card payment shows up on both accounts.
        assertThat(namesOfKind(CategoryKind.TRANSFER)).containsExactly("Own transfer");
    }

    @Test
    void duplicateCategoryNameIsRejected() {
        // UNIQUE(name) from V2: rules and manual fixes find a category by its name.
        assertThatThrownBy(() -> categoryRepository.saveAndFlush(new Category("Groceries", CategoryKind.EXPENSE)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------------------------------------------------------------- link to transactions

    @Test
    void newTransactionIsNotCategorised() {
        Transaction saved = transactionRepository.save(newTransaction());

        entityManager.flush();
        entityManager.clear();

        assertThat(transactionRepository.findById(saved.getId()).orElseThrow().getCategory()).isNull();
    }

    @Test
    void transactionCanBeCategorised() {
        Category groceries = categoryRepository.findByName("Groceries").orElseThrow();
        Transaction transaction = newTransaction();
        transaction.categorise(groceries);
        Transaction saved = transactionRepository.save(transaction);

        entityManager.flush();
        entityManager.clear();

        Transaction loaded = transactionRepository.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getCategory().getName()).isEqualTo("Groceries");
        assertThat(loaded.getCategory().getKind()).isEqualTo(CategoryKind.EXPENSE);
    }

    @Test
    void categoryInUseCannotBeDeleted() {
        Category groceries = categoryRepository.findByName("Groceries").orElseThrow();
        Transaction transaction = newTransaction();
        transaction.categorise(groceries);
        transactionRepository.saveAndFlush(transaction);
        // Without clear(), Hibernate itself refuses (the transaction in memory still points at the
        // category) and the DELETE never reaches the database we want to test.
        entityManager.clear();

        // The foreign key from V2 protects categorised transactions from losing their category.
        categoryRepository.deleteById(groceries.getId());
        assertThatThrownBy(() -> categoryRepository.flush())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private List<String> namesOfKind(CategoryKind kind) {
        return categoryRepository.findAll().stream()
                .filter(category -> category.getKind() == kind)
                .map(Category::getName)
                .toList();
    }

    private Transaction newTransaction() {
        Account account = accountRepository.save(new Account("Test Giro", AccountType.CHECKING, "Test Bank", "EUR"));
        StatementImport statementImport = importRepository.save(new StatementImport(account, "giro.pdf", "hash-giro"));
        LocalDate date = LocalDate.of(2026, 2, 5);
        BigDecimal amount = new BigDecimal("-4.00");
        return new Transaction(statementImport, date, amount, "EUR", "Kartenzahlung Bäckerei Muster",
                Fingerprint.of(date, amount, "Kartenzahlung Bäckerei Muster", 1));
    }
}
