package io.github.hetal306.home_expense_tracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the Home Expense Tracker (./gradlew bootRun).
 * All classes live in packages below this one, so Spring finds them.
 */
@SpringBootApplication
public class HomeExpenseTrackerApplication {

	public static void main(String[] args) {
		SpringApplication.run(HomeExpenseTrackerApplication.class, args);
	}

}
