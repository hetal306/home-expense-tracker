package io.github.hetal306.home_expense_tracker.transaction;

import io.github.hetal306.home_expense_tracker.account.Account;
import io.github.hetal306.home_expense_tracker.category.Category;
import io.github.hetal306.home_expense_tracker.importing.StatementImport;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * One line on a bank or credit card statement. Maps to the "transactions" table.
 */
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "import_id", nullable = false)
    private StatementImport statementImport;

    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    // Negative = money out, positive = money in.
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private String description;

    // Duplicate detector, see Fingerprint.
    @Column(nullable = false, length = 64)
    private String fingerprint;

    // null = not categorised yet (every imported transaction starts like this).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Transaction() {
    }

    /**
     * Note: no Account parameter. The account is taken from the import,
     * so a transaction can never point at a different account than its PDF.
     */
    public Transaction(StatementImport statementImport, LocalDate bookingDate, BigDecimal amount,
                       String currency, String description, String fingerprint) {
        this.statementImport = statementImport;
        this.account = statementImport.getAccount();
        this.bookingDate = bookingDate;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
        this.fingerprint = fingerprint;
    }

    public Long getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public StatementImport getStatementImport() {
        return statementImport;
    }

    public LocalDate getBookingDate() {
        return bookingDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getDescription() {
        return description;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public Category getCategory() {
        return category;
    }

    /**
     * Puts the transaction into a category (by the rule engine or a manual fix, later in Phase 2).
     */
    public void categorise(Category category) {
        this.category = category;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}