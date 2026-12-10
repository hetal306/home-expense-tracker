package io.github.hetal306.home_expense_tracker.importing;

import io.github.hetal306.home_expense_tracker.account.AccountType;

/**
 * Which account a statement belongs to, as told by its parser.
 * <p>
 * Each parser reads exactly one kind of statement (one bank, one account type),
 * so the parser can say "this is the Sparkasse checking account". The import service
 * then finds that account by name, or creates it on the first upload.
 */
public record AccountDetails(String name, AccountType type, String bank, String currency) {
}
