package io.github.hetal306.home_expense_tracker.importing;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StatementImportRepository extends JpaRepository<StatementImport, Long> {

    // Lets the upload answer 409 "already imported" before the UNIQUE constraint on file_hash throws.
    boolean existsByFileHash(String fileHash);
}