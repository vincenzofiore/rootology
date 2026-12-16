package app.rootology.usage;

import app.rootology.notifications.SettableClockContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsageServiceTest extends SettableClockContext {

	static final ZoneId ITALY = ZoneId.of("Europe/Rome");

	@Autowired
	UsageService usage;

	@Value("${rootology.usage.daily-questions}")
	int dailyLimit;

	private static final RunUsage QUESTION = new RunUsage(2, 1200, 80, 0.0049, 1);

	@Test
	void theDailyLimitStopsQuestionsUntilMidnightInItaly() {
		now = Instant.parse("2026-11-04T22:30:00Z"); // 23:30 in Italy: still today
		usage.record("us-Mara", 1, UsageKind.QUESTION, QUESTION);
		usage.record("us-mara", 1, UsageKind.REVIEW, new RunUsage(1, 300, 40, 0.001, 0));
		for (int i = 1; i < dailyLimit; i++) {
			usage.requireQuestionAvailable("us-mara");
			usage.record("us-mara", 1, UsageKind.QUESTION, QUESTION);
		}

		assertThat(usage.today("US-MARA")).isEqualTo(new UsageService.Today(dailyLimit, dailyLimit));
		assertThatThrownBy(() -> usage.requireQuestionAvailable("us-mara")).isInstanceOf(UsageLimitException.class)
			.hasMessageContaining(dailyLimit + " questions for today");

		now = Instant.parse("2026-11-04T23:05:00Z"); // 00:05 in Italy: a new day
		assertThat(usage.today("us-mara").used()).isZero();
		usage.requireQuestionAvailable("us-mara");
	}

	@Test
	@WithMockUser(username = "us-root", roles = "ADMIN")
	void anAdminSeesUsageAndSetsPersonalLimits() {
		now = Instant.parse("2026-11-04T10:00:00Z");
		usage.record("us-nico", 3, UsageKind.QUESTION, QUESTION);
		usage.record("us-nico", 3, UsageKind.QUESTION, QUESTION);
		usage.setLimit("us-root", "us-Nico", 5);

		assertThat(usage.today("us-nico")).isEqualTo(new UsageService.Today(2, 5));
		assertThat(usage.report(7)).filteredOn(u -> u.login().equals("us-nico")).singleElement().satisfies(u -> {
			assertThat(u.questionsToday()).isEqualTo(2);
			assertThat(u.promptTokens()).isEqualTo(2400);
			assertThat(u.costUsd()).isEqualTo(0.0098, org.assertj.core.data.Offset.offset(1e-9));
			assertThat(u.jevCalls()).isEqualTo(2);
			assertThat(u.limit()).isEqualTo(5);
			assertThat(u.personalLimit()).isTrue();
		});

		usage.setLimit("us-root", "us-nico", null);
		assertThat(usage.today("us-nico").limit()).isEqualTo(dailyLimit);
		assertThatThrownBy(() -> usage.setLimit("us-root", "us-nico", -1)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@WithMockUser(username = "us-olaf")
	void onlyAnAdminSeesUsageOrChangesLimits() {
		assertThatThrownBy(() -> usage.report(7)).isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> usage.setLimit("us-olaf", "us-olaf", 100)).isInstanceOf(AccessDeniedException.class);
	}

}
