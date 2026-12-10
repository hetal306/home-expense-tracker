package io.github.hetal306.home_expense_tracker.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    // The import service finds a statement's account by its unique name (see AccountDetails).
    Optional<Account> findByName(String name);
}