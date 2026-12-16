package app.rootology;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The "now" of a test (#192): 15 November 2026, 10:00 in Rome, the same day
 * {@code pipeline.PipelineContext} fixes. {@link TestcontainersConfiguration} makes it
 * the {@code Clock} bean of every Spring test, so no answer depends on the day the suite
 * runs; a plain unit test that builds a bean by hand takes {@link #fixed()} too.
 */
public final class TestClock {

	/** The app's time zone in tests. */
	public static final ZoneId ZONE = ZoneId.of("Europe/Rome");

	/** 15 November 2026, 10:00 in Rome. */
	public static final Instant INSTANT = LocalDate.of(2026, 11, 15).atTime(10, 0).atZone(ZONE).toInstant();

	private TestClock() {
	}

	public static Clock fixed() {
		return Clock.fixed(INSTANT, ZONE);
	}

}
