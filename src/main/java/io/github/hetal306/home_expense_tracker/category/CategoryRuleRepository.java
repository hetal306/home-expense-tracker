package io.github.hetal306.home_expense_tracker.category;

import io.github.hetal306.home_expense_tracker.account.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CategoryRuleRepository extends JpaRepository<CategoryRule, Long> {

    // At most one, see the UNIQUE constraint in V3. The pattern must be normalised.
    Optional<CategoryRule> findByPatternAndAccount(String pattern, Account account);
}
