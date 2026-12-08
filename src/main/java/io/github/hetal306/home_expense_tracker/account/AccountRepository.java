package io.github.hetal306.home_expense_tracker.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Just an interface: Spring Data writes the implementation at startup.
 * JpaRepository<Account, Long> gives us save, findById, findAll, delete... for free.
 */
public interface AccountRepository extends JpaRepository<Account, Long> {

    // Spring reads the method NAME and builds: SELECT ... FROM accounts WHERE name = ?
    Optional<Account> findByName(String name);
}