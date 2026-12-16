package io.github.hetal306.home_expense_tracker.category;

import io.github.hetal306.home_expense_tracker.account.Account;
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

import java.time.OffsetDateTime;
import java.util.Locale;

/**
 * "A word in the description starts with PATTERN -> CATEGORY", optionally for one account only.
 * Maps to the "category_rules" table. Which rule wins when several match: see CategoryRuleMatcher.
 */
@Entity
@Table(name = "category_rules")
public class CategoryRule {

    static final int MIN_PATTERN_LENGTH = 2;   // same as the CHECK constraint in V3

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Always normalised (see normalise), so "rewe" and "REWE" are the same rule for UNIQUE.
    @Column(nullable = false, length = 100)
    private String pattern;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    // null = applies to every account.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private Account account;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected CategoryRule() {
    }

    /**
     * @param account null = the rule applies to every account
     * @throws IllegalArgumentException if the pattern has fewer than 2 characters (after normalising):
     *                                  a one-letter pattern would match almost every description
     */
    public CategoryRule(String pattern, Category category, Account account) {
        String normalised = pattern == null ? "" : normalise(pattern);
        if (normalised.length() < MIN_PATTERN_LENGTH) {
            throw new IllegalArgumentException(
                    "A rule pattern needs at least " + MIN_PATTERN_LENGTH + " characters: '" + pattern + "'");
        }
        this.pattern = normalised;
        this.category = category;
        this.account = account;
    }

    /**
     * The form patterns are stored in and descriptions are compared in:
     * "  Rewe   to go " -> "REWE TO GO". Kept separate from Fingerprint on purpose:
     * the fingerprint's normalisation must never change, this one may.
     */
    static String normalise(String text) {
        return text
                .replace(' ', ' ')
                .strip()
                .replaceAll("\\s+", " ")
                .toUpperCase(Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public String getPattern() {
        return pattern;
    }

    public Category getCategory() {
        return category;
    }

    /**
     * A newer manual correction for the same pattern replaces the older one.
     */
    void changeCategory(Category category) {
        this.category = category;
    }

    public Account getAccount() {
        return account;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
