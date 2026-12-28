package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.account.AccountType;
import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.category.CategoryKind;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import io.github.hetal306.home_expense_tracker.summary.CategoryTotal;
import io.github.hetal306.home_expense_tracker.summary.MonthlySummary;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The summary calculation alone: no database, made-up amounts.
 */
class MonthlySummaryTest {

    private static final YearMonth FEBRUARY = YearMonth.of(2026, 2);

    private static final Category GROCERIES = new Category("Groceries", CategoryKind.EXPENSE);
    private static final Category RENT = new Category("Rent", CategoryKind.EXPENSE);
    private static final Category SALARY = new Category("Salary", CategoryKind.INCOME);
    private static final Category OWN_TRANSFER = new Category("Own transfer", CategoryKind.TRANSFER);

    private final StatementImport giro = statementOf("Test Giro", AccountType.CHECKING);
    private final StatementImport card = statementOf("Test Card", AccountType.CREDIT_CARD);
    private final List<Transaction> transactions = new ArrayList<>();

    @Test
    void addsUpEachCategoryAndTheMonth() {
        add(giro, "-20.00", GROCERIES);
        add(card, "-30.00", GROCERIES);
        add(giro, "-700.00", RENT);
        add(giro, "2500.00", SALARY);

        MonthlySummary summary = summarise();

        assertThat(summary.income()).isEqualByComparingTo("2500.00");
        assertThat(summary.expenses()).isEqualByComparingTo("-750.00");
        assertThat(summary.balance()).isEqualByComparingTo("1750.00");
        assertThat(line(summary, "Groceries").total()).isEqualByComparingTo("-50.00");
        assertThat(line(summary, "Groceries").transactions()).isEqualTo(2);
        assertThat(line(summary, "Groceries").kind()).isEqualTo(CategoryKind.EXPENSE);
    }

    @Test
    void refundLowersTheExpensesInsteadOfCountingAsIncome() {
        add(giro, "-50.00", GROCERIES);
        add(giro, "5.00", GROCERIES);

        MonthlySummary summary = summarise();

        assertThat(summary.income()).isEqualByComparingTo("0.00");
        assertThat(summary.expenses()).isEqualByComparingTo("-45.00");
        assertThat(line(summary, "Groceries").total()).isEqualByComparingTo("-45.00");
    }

    @Test
    void transfersAreLeftOutButCounted() {
        add(giro, "-300.00", OWN_TRANSFER);   // the Giro pays the card bill ...
        add(card, "300.00", OWN_TRANSFER);    // ... and the card receives it
        add(card, "-40.00", GROCERIES);

        MonthlySummary summary = summarise();

        assertThat(names(summary)).containsExactly("Groceries");
        assertThat(summary.income()).isEqualByComparingTo("0.00");
        assertThat(summary.expenses()).isEqualByComparingTo("-40.00");
        assertThat(summary.transfersLeftOut()).isEqualTo(2);
    }

    @Test
    void uncategorisedIsItsOwnLineSplitIntoIncomeAndExpensesBySign() {
        add(giro, "-100.00", null);
        add(giro, "40.00", null);
        add(giro, "-10.00", GROCERIES);

        MonthlySummary summary = summarise();

        CategoryTotal uncategorised = line(summary, "Uncategorised");
        assertThat(uncategorised.kind()).isNull();
        assertThat(uncategorised.total()).isEqualByComparingTo("-60.00");
        assertThat(uncategorised.transactions()).isEqualTo(2);
        assertThat(summary.income()).isEqualByComparingTo("40.00");
        assertThat(summary.expenses()).isEqualByComparingTo("-110.00");
    }

    @Test
    void biggestAmountFirstAndUncategorisedLast() {
        add(giro, "-50.00", GROCERIES);
        add(giro, "-1000.00", null);           // biggest, but still last
        add(giro, "2500.00", SALARY);
        add(giro, "-700.00", RENT);

        assertThat(names(summarise())).containsExactly("Salary", "Rent", "Groceries", "Uncategorised");
    }

    @Test
    void sameAmountIsSortedByName() {
        add(giro, "-50.00", RENT);
        add(giro, "-50.00", GROCERIES);

        assertThat(names(summarise())).containsExactly("Groceries", "Rent");
    }

    @Test
    void emptyMonthGivesZerosAndNoLines() {
        MonthlySummary summary = summarise();

        assertThat(summary.month()).isEqualTo(FEBRUARY);
        assertThat(summary.income()).isEqualByComparingTo("0.00");
        assertThat(summary.expenses()).isEqualByComparingTo("0.00");
        assertThat(summary.balance()).isEqualByComparingTo("0.00");
        assertThat(summary.categories()).isEmpty();
        assertThat(summary.transfersLeftOut()).isZero();
    }

    private void add(StatementImport statement, String amount, Category category) {
        Transaction transaction = new Transaction(statement, LocalDate.of(2026, 2, 10), new BigDecimal(amount),
                "EUR", "Made-up line", "fingerprint-" + transactions.size());
        transaction.categorise(category);
        transactions.add(transaction);
    }

    private MonthlySummary summarise() {
        return MonthlySummary.of(FEBRUARY, null, transactions);
    }

    private static CategoryTotal line(MonthlySummary summary, String category) {
        return summary.categories().stream()
                .filter(line -> line.category().equals(category))
                .findFirst()
                .orElseThrow();
    }

    private static List<String> names(MonthlySummary summary) {
        return summary.categories().stream().map(CategoryTotal::category).toList();
    }

    private static StatementImport statementOf(String accountName, AccountType type) {
        return new StatementImport(new Account(accountName, type, "Test Bank", "EUR"), "test.pdf", "hash");
    }
}
