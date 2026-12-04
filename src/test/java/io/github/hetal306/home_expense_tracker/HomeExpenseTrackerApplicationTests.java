package io.github.hetal306.home_expense_tracker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class HomeExpenseTrackerApplicationTests {

	@Test
	void contextLoads() {
	}

}
