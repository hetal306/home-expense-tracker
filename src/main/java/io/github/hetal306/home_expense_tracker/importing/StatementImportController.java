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
 * The HTTP door for statement uploads. Only HTTP things happen here; the work is in the service.
 * <p>
 * Manual equivalent:
 * <pre>
 * curl -i -F "file=@private-data/my-statement.pdf;type=application/pdf" http://localhost:8080/api/imports
 * </pre>
 * {@code -F} sends a multipart/form-data request (what an HTML upload form sends), with one part
 * called "file". In Postman: Body -> form-data -> key "file", type File.
 */
@RestController                    // every method returns data (JSON), not an HTML page
@RequestMapping("/api/imports")    // base URL for all methods in this class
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
    @ResponseStatus(HttpStatus.CREATED)   // a new import was created -> 201 instead of the default 200
    public ImportResult upload(@RequestParam("file") MultipartFile file) throws IOException {
        // @RequestParam("file"): take the part called "file". If it's missing, Spring answers 400 itself.
        // getBytes() reads the whole upload into memory: fine, statements are small (limit 1 MB).
        return importService.importStatement(file.getOriginalFilename(), file.getBytes());
    }
}
