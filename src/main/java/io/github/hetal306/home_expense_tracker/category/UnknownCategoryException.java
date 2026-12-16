package io.github.hetal306.home_expense_tracker.category;

import java.util.List;

/**
 * A request named a category that doesn't exist. The message lists the valid names.
 * The error handler turns it into 422 Unprocessable Content.
 */
public class UnknownCategoryException extends RuntimeException {

    public UnknownCategoryException(String name, List<String> validNames) {
        super("Category '" + name + "' does not exist. Available: " + String.join(", ", validNames) + ".");
    }
}
