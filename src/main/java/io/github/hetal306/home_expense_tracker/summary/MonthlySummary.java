package io.github.hetal306.home_expense_tracker.summary;

import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.category.CategoryKind;
import io.github.hetal306.home_expense_tracker.transaction.Transaction;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What GET /api/summary returns: income, expenses and the total per category for one month.
 * <p>
 * Transactions in a TRANSFER category are left out: a card bill paid from the Giro appears on both
 * accounts and would otherwise count twice. {@code transfersLeftOut} says how many there were.
 * <p>
 * Income and expenses follow the category's kind, not the sign: a +5,00 refund in Groceries lowers
 * the expenses instead of counting as income. Uncategorised transactions have no kind, so they go by
 * sign: money in = income, money out = expenses.
 * <p>
 * All accounts are EUR today, so amounts are added up without converting.
 *
 * @param accountId  null = all accounts
 * @param expenses   negative = money out, like every amount in this app
 * @param balance    income + expenses
 * @param categories biggest amount first (spending or income), "Uncategorised" always last
 */
public record MonthlySummary(
        YearMonth month,
        Long accountId,
        BigDecimal income,
        BigDecimal expenses,
        BigDecimal balance,
        List<CategoryTotal> categories,
        int transfersLeftOut) {

    static final String UNCATEGORISED = "Uncategorised";

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private static final Comparator<CategoryTotal> BIGGEST_FIRST =
            Comparator.comparing((CategoryTotal line) -> line.category().equals(UNCATEGORISED))
                    .thenComparing(line -> line.total().abs(), Comparator.reverseOrder())
                    .thenComparing(CategoryTotal::category);

    /**
     * @param transactions this month's transactions, with their category loaded
     */
    public static MonthlySummary of(YearMonth month, Long accountId, List<Transaction> transactions) {
        Map<String, Line> lines = new LinkedHashMap<>();
        BigDecimal income = ZERO;
        BigDecimal expenses = ZERO;
        int transfersLeftOut = 0;

        for (Transaction transaction : transactions) {
            Category category = transaction.getCategory();
            CategoryKind kind = category == null ? null : category.getKind();
            BigDecimal amount = transaction.getAmount();

            if (kind == CategoryKind.TRANSFER) {
                transfersLeftOut++;
                continue;
            }
            boolean isIncome = kind == null ? amount.signum() > 0 : kind == CategoryKind.INCOME;
            if (isIncome) {
                income = income.add(amount);
            } else {
                expenses = expenses.add(amount);
            }
            String name = category == null ? UNCATEGORISED : category.getName();
            lines.computeIfAbsent(name, key -> new Line(kind)).add(amount);
        }

        List<CategoryTotal> categories = new ArrayList<>();
        lines.forEach((name, line) -> categories.add(new CategoryTotal(name, line.kind, line.total, line.count)));
        categories.sort(BIGGEST_FIRST);

        return new MonthlySummary(month, accountId, income, expenses, income.add(expenses),
                List.copyOf(categories), transfersLeftOut);
    }

    private static final class Line {
        private final CategoryKind kind;
        private BigDecimal total = ZERO;
        private int count;

        Line(CategoryKind kind) {
            this.kind = kind;
        }

        void add(BigDecimal amount) {
            total = total.add(amount);
            count++;
        }
    }
}
