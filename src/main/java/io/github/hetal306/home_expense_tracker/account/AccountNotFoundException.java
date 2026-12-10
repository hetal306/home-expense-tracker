package io.github.hetal306.home_expense_tracker.account;

/**
 * A request named an account id that doesn't exist. The error handler turns it into 404 Not Found.
 */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(Long accountId) {
        super("Account " + accountId + " does not exist.");
    }
}
