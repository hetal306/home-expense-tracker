package io.github.hetal306.home_expense_tracker.transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Calculates the duplicate-detection fingerprint of a statement line.
 * <p>
 * WARNING: never change this algorithm once real data is stored.
 * Old rows keep their old fingerprints, so after a change the same line
 * would get a NEW fingerprint and duplicates would slip through.
 * (FingerprintTest.knownInputGivesKnownFingerprint guards against this.)
 */
public final class Fingerprint {

    // final class + private constructor = a "utility class": only static methods, never instantiated.
    private Fingerprint() {
    }

    /**
     * @param occurrence 1 for the first identical line in a statement, 2 for the second, and so on
     * @return 64 lowercase hex characters (SHA-256)
     */
    public static String of(LocalDate bookingDate, BigDecimal amount, String description, int occurrence) {
        String input = bookingDate                       // LocalDate.toString() is always yyyy-MM-dd
                + "|" + normaliseAmount(amount)
                + "|" + normaliseDescription(description)
                + "|" + occurrence;
        // The "|" separators keep fields apart: without them, different fields could
        // run together into the same text and produce the same hash.
        return sha256Hex(input);
    }

    /**
     * 23.5 and 23.50 must give the same text: always exactly 2 decimals.
     */
    private static String normaliseAmount(BigDecimal amount) {
        // UNNECESSARY = throw ArithmeticException instead of silently rounding 23.456.
        // A statement amount with 3 decimals means the parser read something wrong: fail loudly.
        return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    /**
     * "  rewe   markt " and "REWE MARKT" must give the same text.
     */
    private static String normaliseDescription(String description) {
        return description
                .replace('\u00A0', ' ')        // non-breaking space (common in PDFs) -> normal space
                .strip()                        // remove spaces at both ends
                .replaceAll("\\s+", " ")        // any run of whitespace -> one space
                .toUpperCase(Locale.ROOT);      // ROOT: same result on every computer, whatever its language
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);  // 32 bytes -> 64 hex characters
        } catch (NoSuchAlgorithmException e) {
            // Every Java runtime is required to support SHA-256, so this can't really happen.
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}