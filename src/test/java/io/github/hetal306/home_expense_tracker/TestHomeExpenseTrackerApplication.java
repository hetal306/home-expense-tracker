package io.github.hetal306.home_expense_tracker;

import org.springframework.boot.SpringApplication;

public class TestHomeExpenseTrackerApplication {

	public static void main(String[] args) {
		SpringApplication.from(HomeExpenseTrackerApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
