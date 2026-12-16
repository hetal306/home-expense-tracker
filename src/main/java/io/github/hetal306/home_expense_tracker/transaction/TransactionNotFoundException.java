package io.github.hetal306.home_expense_tracker.transaction;

/**
 * A request named a transaction id that doesn't exist. The error handler turns it into 404 Not Found.
 */
public class TransactionNotFoundException extends RuntimeException {

    public TransactionNotFoundException(Long transactionId) {
        super("Transaction " + transactionId + " does not exist.");
    }
}
