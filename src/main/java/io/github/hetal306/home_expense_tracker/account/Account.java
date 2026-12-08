package io.github.hetal306.home_expense_tracker.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity                      // "Hibernate, this class maps to a table"
@Table(name = "accounts")    // ...this table (the default would be "account")
public class Account {

    @Id                                                  // primary key
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // the DB generates it (GENERATED ALWAYS AS IDENTITY)
    private Long id;                                     // Long, not long: it's null until saved

    @Column(nullable = false, length = 100, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)   // store "CHECKING", not 0. With numbers, reordering the enum would corrupt data.
    @Column(nullable = false, length = 20)
    private AccountType type;

    @Column(nullable = false, length = 100)
    private String bank;

    @Column(nullable = false, length = 3)
    private String currency;

    @CreationTimestamp                       // Hibernate fills this with "now" on insert
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;        // OffsetDateTime <-> TIMESTAMPTZ

    /**
     * JPA needs a no-argument constructor to create objects from rows. protected = only JPA should use it.
     */
    protected Account() {
    }

    /**
     * The constructor our code uses. No id or createdAt: those are generated.
     */
    public Account(String name, AccountType type, String bank, String currency) {
        this.name = name;
        this.type = type;
        this.bank = bank;
        this.currency = currency;
    }

    // Getters only, no setters yet: we'll add them when something really needs to change a field.
    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public AccountType getType() {
        return type;
    }

    public String getBank() {
        return bank;
    }

    public String getCurrency() {
        return currency;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}