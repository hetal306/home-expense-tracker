package io.github.hetal306.home_expense_tracker.importing;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Upload endpoint for PDF statements. The work happens in StatementImportService.
 * <pre>
 * curl -i -F "file=@private-data/my-statement.pdf;type=application/pdf" http://localhost:8080/api/imports
 * </pre>
 */
@RestController
@RequestMapping("/api/imports")
public class StatementImportController {

    private final StatementImportService importService;

    public StatementImportController(StatementImportService importService) {
        this.importService = importService;
    }

    /**
     * POST /api/imports with a multipart part named "file".
     * 201 Created + ImportResult as JSON on success. Errors: see web/ApiExceptionHandler.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResult upload(@RequestParam("file") MultipartFile file) throws IOException {
        // Whole file in memory: fine, statements are small (limit 1 MB).
        return importService.importStatement(file.getOriginalFilename(), file.getBytes());
    }
}
