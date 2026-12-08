package io.github.hetal306.home_expense_tracker.importing;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Turns PDF bytes into text lines. Knows nothing about banks.
 *
 * @Component = Spring creates one instance and can inject it where needed (the upload step, later).
 * In tests we can still just write "new PdfTextExtractor()".
 */
@Component
public class PdfTextExtractor {

    public List<String> extractLines(byte[] pdfBytes) {
        // try-with-resources: the document is closed automatically, even if something fails
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {

            PDFTextStripper stripper = new PDFTextStripper();
            // Text inside a PDF isn't always stored in reading order.
            // Sort by position = read top-to-bottom, left-to-right, like a human.
            stripper.setSortByPosition(true);

            List<String> lines = stripper.getText(document)
                    .lines()                        // split on any line ending (\n or \r\n)
                    .map(String::stripTrailing)     // remove trailing spaces
                    .filter(line -> !line.isBlank())
                    .toList();

            if (lines.isEmpty()) {
                // A scanned statement is just a picture: no text to read.
                // Fail loudly. Silently importing "0 transactions" would hide the problem.
                throw new PdfReadException(
                        "PDF contains no text. It may be a scanned image (not supported yet).");
            }
            return lines;

        } catch (InvalidPasswordException e) {
            // Must come BEFORE IOException: InvalidPasswordException is a subclass of it.
            throw new PdfReadException("PDF is password-protected.", e);
        } catch (IOException e) {
            throw new PdfReadException("File is not a readable PDF.", e);
        }
    }
}