package io.github.hetal306.home_expense_tracker.category;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    // Rules and manual fixes (later in Phase 2) refer to categories by their unique name.
    Optional<Category> findByName(String name);
}
