package io.github.hetal306.home_expense_tracker.category;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Guesses which part of a description names the shop or payee, so a manual correction can become a rule:
 * "Kartenzahlung Bäckerei Muster 2026-02-05T08:00" -> "BÄCKEREI MUSTER".
 * <p>
 * It skips the bank's booking type at the start, then takes at most two words and stops at the first
 * number, reference or separator. Two words, because one is often too general ("BÄCKEREI") and more
 * would include the city or purpose, which change from payment to payment.
 * <p>
 * No guess is better than a bad one: a rule for "KARTENZAHLUNG" would put every card payment into the
 * same category.
 */
public final class RulePatternGuesser {

    private static final int MAX_WORDS = 2;
    private static final int MIN_LENGTH = 3;
    private static final int MAX_LENGTH = 100;   // category_rules.pattern is VARCHAR(100)

    // Sparkasse booking types: they say how money moved, not who got it.
    // "GUTSCHRIFTÜBERWEISUNG" is one word because PDFBox glues the two together.
    // Not listed on purpose: ENTGELTABRECHNUNG and EINZAHLUNG, which do say what the payment was.
    private static final Set<String> BOOKING_TYPE_WORDS = Set.of(
            "KARTENZAHLUNG", "LASTSCHRIFT", "BASISLASTSCHRIFT", "SEPA-BASISLASTSCHRIFT", "EINZUG",
            "ÜBERWEISUNG", "ECHTZEITÜBERWEISUNG", "ECHTZEIT-ÜBERWEISUNG", "DAUERAUFTRAG", "ONLINE", "SEPA",
            "GUTSCHRIFT", "GUTSCHRIFTÜBERWEISUNG", "LOHN", "GEHALT", "RENTE");

    // Text after these words is never part of the payee ("DATUM 02.09.2026", "siehe Anlage Nr. 1").
    private static final Set<String> STOP_WORDS = Set.of("DATUM", "SIEHE");

    // They collect money for many shops, so their own name says nothing about the category.
    private static final Set<String> PAYMENT_SERVICES = Set.of("PAYPAL", "KLARNA");

    // A date, time, card number or reference has 3+ digits or no letters at all ("-", "05", "10.00").
    // "1&1" is a name and passes.
    private static final Pattern NUMBER_OR_SEPARATOR = Pattern.compile("(?:.*\\d){3}.*|[^\\p{L}&]+");

    private RulePatternGuesser() {
    }

    /**
     * @return text to use as a rule pattern (always part of the normalised description),
     * or empty if nothing in the description names a shop or payee
     */
    public static Optional<String> guess(String description) {
        List<String> words = new ArrayList<>();

        for (String word : CategoryRule.normalise(description).split(" ")) {
            if (words.isEmpty() && BOOKING_TYPE_WORDS.contains(withoutTrailingPunctuation(word))) {
                continue;
            }
            // Card payments: "EDEKA//MUSTERSTADT/DE" = shop//city/country.
            int cityStart = word.indexOf("//");
            String name = cityStart >= 0 ? word.substring(0, cityStart) : word;
            if (STOP_WORDS.contains(name) || NUMBER_OR_SEPARATOR.matcher(name).matches()) {
                break;
            }
            if (!name.isEmpty()) {
                words.add(name);
            }
            if (cityStart >= 0 || words.size() == MAX_WORDS) {
                break;
            }
        }

        if (namesOnlyAPaymentService(words)) {
            return Optional.empty();
        }
        String pattern = withoutTrailingPunctuation(String.join(" ", words));
        if (pattern.length() > MAX_LENGTH) {
            pattern = pattern.substring(0, MAX_LENGTH).strip();
        }
        return pattern.length() < MIN_LENGTH ? Optional.empty() : Optional.of(pattern);
    }

    /**
     * "PAYPAL EUROPE" -> true, "PAYPAL *MUSTERSHOP" -> false: after the * comes the real shop.
     */
    private static boolean namesOnlyAPaymentService(List<String> words) {
        return !words.isEmpty()
                && PAYMENT_SERVICES.contains(withoutTrailingPunctuation(words.getFirst()))
                && (words.size() == 1 || !words.get(1).startsWith("*"));
    }

    private static String withoutTrailingPunctuation(String text) {
        return text.replaceAll("[,;:/]+$", "");
    }
}
