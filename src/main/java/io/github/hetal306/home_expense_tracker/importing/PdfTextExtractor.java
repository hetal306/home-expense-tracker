package io.github.hetal306.home_expense_tracker.importing;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Turns PDF bytes into text lines. Knows nothing about banks: the parsers work on these lines.
 */
@Component
public class PdfTextExtractor {

    /**
     * Reads all text of all pages, top-to-bottom, left-to-right.
     *
     * @param pdfBytes the uploaded file, exactly as received
     * @return the non-blank lines, trailing spaces removed (never empty)
     * @throws PdfReadException if the bytes are not a readable PDF, the PDF is password-protected,
     *                          or it contains no text at all (e.g. a scanned image)
     */
    public List<String> extractLines(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {

            PDFTextStripper stripper = new PDFTextStripper();
            // Statement PDFs don't store text in reading order; the parsers rely on line order.
            stripper.setSortByPosition(true);

            List<String> lines = stripper.getText(document)
                    .lines()
                    .map(String::stripTrailing)
                    .filter(line -> !line.isBlank())
                    .toList();

            if (lines.isEmpty()) {
                // A scanned statement is just a picture. Fail loudly: importing "0 transactions" would hide it.
                throw new PdfReadException(
                        "PDF contains no text. It may be a scanned image (not supported yet).");
            }
            return lines;

        } catch (InvalidPasswordException e) {
            throw new PdfReadException("PDF is password-protected.", e);
        } catch (IOException e) {
            throw new PdfReadException("File is not a readable PDF.", e);
        }
    }
}