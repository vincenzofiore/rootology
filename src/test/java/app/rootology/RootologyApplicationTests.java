package app.rootology;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RootologyApplicationTests {

	@Autowired
	Clock clock;

	@Test
	void contextLoads() {
	}

	/**
	 * The default "now" of every Spring test is fixed: see TestcontainersConfiguration
	 * (#192).
	 */
	@Test
	void theClockIsFixedByDefault() {
		assertThat(clock.instant()).isEqualTo(TestClock.INSTANT);
		assertThat(clock.getZone()).isEqualTo(TestClock.ZONE);
	}

}
