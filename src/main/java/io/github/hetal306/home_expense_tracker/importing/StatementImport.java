package io.github.hetal306.home_expense_tracker.importing;

import io.github.hetal306.home_expense_tracker.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * One uploaded PDF statement. Maps to the "imports" table.
 */
@Entity
@Table(name = "imports")
public class StatementImport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // MANY imports belong to ONE account.
    // LAZY = don't load the Account from the DB until someone calls getAccount().
    //        (The default for @ManyToOne is EAGER, which loads it every time, usually wastefully.)
    // optional = false: every import MUST have an account (matches NOT NULL in V1).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)  // the foreign key column in "imports"
    private Account account;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_hash", nullable = false, length = 64, unique = true)
    private String fileHash;

    // LocalDate <-> DATE (a date with no time, no time zone)
    @Column(name = "period_start")
    private LocalDate periodStart;

    @Column(name = "period_end")
    private LocalDate periodEnd;

    // BigDecimal <-> NUMERIC(12,2). Exact decimals: the Java side of "never use double for money".
    @Column(name = "opening_balance", precision = 12, scale = 2)
    private BigDecimal openingBalance;

    @Column(name = "closing_balance", precision = 12, scale = 2)
    private BigDecimal closingBalance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ImportStatus status;

    @Column(name = "error_message")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "imported_at", nullable = false, updatable = false)
    private OffsetDateTime importedAt;

    protected StatementImport() {
    }

    /**
     * A new upload always starts as PENDING.
     */
    public StatementImport(Account account, String fileName, String fileHash) {
        this.account = account;
        this.fileName = fileName;
        this.fileHash = fileHash;
        this.status = ImportStatus.PENDING;
    }

    // Instead of setters, two methods that describe what happens in the business.
    // This makes impossible states harder: you can't set COMPLETED without the balances.

    /**
     * Parsing succeeded: record what the statement said.
     */
    public void markCompleted(LocalDate periodStart, LocalDate periodEnd,
                              BigDecimal openingBalance, BigDecimal closingBalance) {
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.openingBalance = openingBalance;
        this.closingBalance = closingBalance;
        this.status = ImportStatus.COMPLETED;
    }

    /**
     * Parsing failed: record why.
     */
    public void markFailed(String errorMessage) {
        this.errorMessage = errorMessage;
        this.status = ImportStatus.FAILED;
    }

    public Long getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFileHash() {
        return fileHash;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public BigDecimal getClosingBalance() {
        return closingBalance;
    }

    public ImportStatus getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public OffsetDateTime getImportedAt() {
        return importedAt;
    }
}