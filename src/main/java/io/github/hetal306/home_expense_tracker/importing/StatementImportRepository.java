package io.github.hetal306.home_expense_tracker.importing;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StatementImportRepository extends JpaRepository<StatementImport, Long> {

    // Spring builds: SELECT COUNT(*) > 0 FROM imports WHERE file_hash = ?
    // Later, the upload endpoint will use this to say "you already imported this file"
    // politely, instead of letting the UNIQUE constraint throw an ugly error.
    boolean existsByFileHash(String fileHash);
}