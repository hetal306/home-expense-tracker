package io.github.hetal306.home_expense_tracker;

import io.github.hetal306.home_expense_tracker.importing.PdfReadException;
import io.github.hetal306.home_expense_tracker.importing.PdfTextExtractor;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextExtractorTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    void extractsLinesInReadingOrder() {
        byte[] pdf = TestPdfs.withLines(
                "Kontoauszug",
                "05.11.2026 REWE MARKT -23,45",
                "06.11.2026 GEHALT 2.500,00");

        assertThat(extractor.extractLines(pdf)).containsExactly(
                "Kontoauszug",
                "05.11.2026 REWE MARKT -23,45",
                "06.11.2026 GEHALT 2.500,00");
    }

    @Test
    void keepsGermanCharactersAndEuroSign() {
        // German statements are full of umlauts: they must survive extraction.
        byte[] pdf = TestPdfs.withLines("Bäckerei Müller, Hauptstraße -4,80 €");

        assertThat(extractor.extractLines(pdf)).containsExactly("Bäckerei Müller, Hauptstraße -4,80 €");
    }

    @Test
    void rejectsFileThatIsNotAPdf() {
        byte[] notAPdf = "just some text, not a PDF".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> extractor.extractLines(notAPdf))
                .isInstanceOf(PdfReadException.class)
                .hasMessageContaining("not a readable PDF");
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> extractor.extractLines(new byte[0]))
                .isInstanceOf(PdfReadException.class)
                .hasMessageContaining("not a readable PDF");
    }

    @Test
    void rejectsPdfWithoutTextLikeAScan() {
        byte[] pageWithNoText = TestPdfs.withLines();

        assertThatThrownBy(() -> extractor.extractLines(pageWithNoText))
                .isInstanceOf(PdfReadException.class)
                .hasMessageContaining("no text");
    }

    @Test
    void rejectsPasswordProtectedPdf() {
        byte[] pdf = TestPdfs.passwordProtected("secret statement");

        assertThatThrownBy(() -> extractor.extractLines(pdf))
                .isInstanceOf(PdfReadException.class)
                .hasMessageContaining("password");
    }
}