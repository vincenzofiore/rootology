package app.rootology.notifications;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import app.rootology.resilience.CircuitBreaker;
import app.rootology.resilience.CircuitBreakers;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * The Bot API client (#38), without calling Telegram: what it sends, how it reads
 * Telegram's answers, and that the token, which sits in every request path, reaches
 * neither a log line nor a metric.
 */
class TelegramClientTest {

	/** A token shaped like a real one, so the path is realistic; never a real token. */
	static final String TOKEN = "123456789:AAH-test-token-not-real";
	static final long CHAT = 9876543210L;

	private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

	private final CircuitBreakers circuits = new CircuitBreakers(meters);

	private final CircuitBreaker sends = circuits.forService(TelegramClient.SERVICE);

	private final CircuitBreaker polls = circuits.forService(TelegramClient.UPDATES_SERVICE);

	private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

	private final Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);

	private MockRestServiceServer server;

	/** Movable, so a test can wait out a Telegram retry_after without sleeping. */
	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-22T08:00:00Z"));

	private TelegramClient client;

	@BeforeEach
	void clientWithAStub() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		RestClient stub = builder.build();
		client = new TelegramClient(stub, stub, "https://api.telegram.org", TOKEN, 25, sends, polls, clock);
		logs.start();
		root.addAppender(logs);
	}

	@AfterEach
	void release() {
		root.detachAppender(logs);
		logs.stop();
	}

	@Test
	void aMessageIsPlainTextToThePrivateChat() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(content().json("{\"chat_id\":9876543210,\"text\":\"Rootology — ciao\"}", true))
			.andRespond(withSuccess("{\"ok\":true,\"result\":{}}", MediaType.APPLICATION_JSON));

		assertThat(client.send(CHAT, "Rootology — ciao")).isEqualTo(TelegramClient.Delivery.SENT);
		server.verify();
		assertThat(sends.failing()).isFalse();
	}

	@Test
	void onlyFourZeroThreeMeansTheChatIsGone() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":403,\"description\":\"Forbidden: bot was blocked by the user\"}"));
		assertThat(client.send(CHAT, "x")).isEqualTo(TelegramClient.Delivery.CHAT_GONE);

		// Another 4xx is our own bad request: one message lost, the chat is fine, nobody
		// is unlinked.
		server.reset();
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":400,\"description\":\"Bad Request: chat not found\"}"));
		assertThat(client.send(CHAT, "x")).isEqualTo(TelegramClient.Delivery.DROPPED);
		assertThat(sends.state()).isEqualTo(CircuitBreaker.State.CLOSED);
	}

	@Test
	void aRefusedTokenIsNeverMistakenForOneBadChat() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":401,\"description\":\"Unauthorized\"}"));

		assertThat(client.send(CHAT, "x")).as("a bad token loses nothing silently")
			.isEqualTo(TelegramClient.Delivery.UNAVAILABLE);
		assertThat(sends.failing()).isTrue();
	}

	@Test
	void aRateLimitAsksForPatienceAndKeepsTheCircuitClosed() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests\","
						+ "\"parameters\":{\"retry_after\":7}}"));

		assertThat(client.send(CHAT, "x")).isEqualTo(TelegramClient.Delivery.RETRY);
		assertThat(sends.state()).isEqualTo(CircuitBreaker.State.CLOSED);
		assertThat(logged()).anyMatch(line -> line.contains("7"));
	}

	@Test
	void aFailingTelegramOpensTheCircuitAfterThreeTries() {
		server
			.expect(ExpectedCount.times(CircuitBreaker.FAILURE_THRESHOLD),
					requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.BAD_GATEWAY));
		for (int i = 0; i < CircuitBreaker.FAILURE_THRESHOLD; i++) {
			assertThat(client.send(CHAT, "x")).isEqualTo(TelegramClient.Delivery.UNAVAILABLE);
		}
		assertThat(sends.state()).isEqualTo(CircuitBreaker.State.OPEN);
		// Open: no call is made, and nothing waits on a timeout.
		assertThat(client.send(CHAT, "x")).isEqualTo(TelegramClient.Delivery.UNAVAILABLE);
	}

	@Test
	void theUsernameComesFromGetMeOnceAndStaysCached() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/getMe"))
			.andRespond(withSuccess("{\"ok\":true,\"result\":{\"id\":1,\"username\":\"rootology_bot\"}}",
					MediaType.APPLICATION_JSON));

		assertThat(client.botUsername()).contains("rootology_bot");
		assertThat(client.botUsername()).as("asked once").contains("rootology_bot");
		server.verify();
	}

	@Test
	void withoutATokenNothingIsEverCalled() {
		TelegramClient unconfigured = new TelegramClient(RestClient.create(), RestClient.create(),
				"https://api.telegram.org", " ", 25, sends, polls, clock);

		assertThat(unconfigured.configured()).isFalse();
		assertThat(unconfigured.send(CHAT, "x")).isEqualTo(TelegramClient.Delivery.UNAVAILABLE);
		assertThat(unconfigured.botUsername()).isEmpty();
		assertThat(unconfigured.updates(0)).isEmpty();
		server.verify(); // no request was made
	}

	@Test
	void theUpdatesCarryTheOffsetAndOnlyTheTwoKindsWeRead() {
		server
			.expect(requestTo(org.hamcrest.Matchers.allOf(
					org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates"),
					org.hamcrest.Matchers.containsString("offset=41"),
					org.hamcrest.Matchers.containsString("timeout=25"))))
			.andRespond(withSuccess("{\"ok\":true,\"result\":[{\"update_id\":41,"
					+ "\"message\":{\"message_id\":1,\"chat\":{\"id\":42,\"type\":\"private\"},"
					+ "\"text\":\"/start abc\"}}]}", MediaType.APPLICATION_JSON));

		Optional<List<TelegramClient.Update>> updates = client.updates(41);

		assertThat(updates).isPresent();
		assertThat(updates.get()).singleElement().satisfies(update -> {
			assertThat(update.id()).isEqualTo(41);
			assertThat(update.message().chat().privateChat()).isTrue();
			assertThat(update.message().text()).isEqualTo("/start abc");
		});
	}

	/**
	 * A revoked token (#157 scenario 1): polling must settle instead of asking and
	 * complaining at every tick. After the failure threshold the poll circuit opens, so
	 * the next polls make no request and write no line. (That the scheduled interval is
	 * not stretched once the calls become instant is a property of the scheduler, not of
	 * this class: see the summary.)
	 */
	@Test
	void aRefusedTokenStopsThePollFromAskingAndComplainingEveryTick() {
		server
			.expect(ExpectedCount.times(CircuitBreaker.FAILURE_THRESHOLD),
					requestTo(org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates")))
			.andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":401,\"description\":\"Unauthorized\"}"));
		for (int i = 0; i < CircuitBreaker.FAILURE_THRESHOLD; i++) {
			assertThat(client.updates(0)).isEmpty();
		}
		assertThat(polls.state()).isEqualTo(CircuitBreaker.State.OPEN);

		int linesWhileFailing = logged().size();
		for (int i = 0; i < 5; i++) {
			assertThat(client.updates(0)).isEmpty();
		}

		server.verify(); // the five later polls made no request
		assertThat(logged()).as("no line per poll while the circuit is open").hasSize(linesWhileFailing);
	}

	/**
	 * A 5xx (or a timeout, which is the same catch) is not an answer: the batch is not
	 * read, so the offset stays where it was and the next poll gets the same updates
	 * back.
	 */
	@Test
	void aFailedPollAsksForTheSameUpdatesAgain() {
		server.expect(requestTo(org.hamcrest.Matchers.allOf(
				org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates"),
				org.hamcrest.Matchers.containsString("offset=41"))))
			.andRespond(withStatus(HttpStatus.BAD_GATEWAY));
		server
			.expect(requestTo(org.hamcrest.Matchers.allOf(
					org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates"),
					org.hamcrest.Matchers.containsString("offset=41"))))
			.andRespond(withSuccess("{\"ok\":true,\"result\":[{\"update_id\":41,"
					+ "\"message\":{\"message_id\":1,\"chat\":{\"id\":42,\"type\":\"private\"},"
					+ "\"text\":\"/start abc\"}}]}", MediaType.APPLICATION_JSON));

		assertThat(client.updates(41)).as("the failed poll").isEmpty();
		assertThat(client.updates(41)).as("nothing lost").isPresent();
		assertThat(polls.state()).isEqualTo(CircuitBreaker.State.CLOSED);
		server.verify();
	}

	/**
	 * Telegram's limit is 4096 characters; a longer text is refused (400). Losing it is
	 * acceptable — the app cuts texts before they get here — but never silently.
	 */
	@Test
	void aMessageOverTheLimitIsNeverLostWithoutALogLine() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":400," + "\"description\":\"Bad Request: message is too long\"}"));

		assertThat(client.send(CHAT, "a".repeat(4097))).isEqualTo(TelegramClient.Delivery.DROPPED);

		assertThat(logged()).as("a refused message leaves a line in the log")
			.anyMatch(line -> line.contains("Telegram refused one message") && line.contains("400"));
	}

	@Test
	void theTokenAndTheChatIdReachNeitherTheLogsNorTheMetrics() {
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/sendMessage"))
			.andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":403}"));
		server.expect(requestTo("https://api.telegram.org/bot" + TOKEN + "/getMe"))
			.andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

		client.send(CHAT, "x");
		client.botUsername();

		assertThat(logged()).isNotEmpty()
			.noneMatch(line -> line.contains(TOKEN))
			.noneMatch(line -> line.contains(String.valueOf(CHAT)));
		List<String> meterIds = meters.getMeters()
			.stream()
			.map(meter -> meter.getId() + " " + meter.getId().getTags())
			.toList();
		assertThat(meterIds).isNotEmpty().noneMatch(id -> id.contains(TOKEN) || id.contains(String.valueOf(CHAT)));
		// No observation registry: the static RestClient records no http.client.requests
		// at all.
		assertThat(meters.find("http.client.requests").meters()).isEmpty();
	}

	/**
	 * A 429 on getUpdates carries {@code parameters.retry_after} (audit #157): the next
	 * call is not made before it, or Telegram answers 429 again. Until then no request is
	 * made at all, the circuit stays closed and the wait is logged once at info.
	 */
	@Test
	void aRateLimitedPollIsNotAskedAgainBeforeRetryAfter() {
		server
			.expect(ExpectedCount.once(),
					requestTo(org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates")))
			.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests\","
						+ "\"parameters\":{\"retry_after\":30}}"));

		assertThat(client.updates(41)).isEmpty();
		int linesWhileWaiting = logged().size();
		for (int i = 0; i < 5; i++) {
			clock.advance(Duration.ofSeconds(5));
			assertThat(client.updates(41)).as("no call before retry_after").isEmpty();
		}

		server.verify(); // one request only: the five polls made none
		assertThat(polls.state()).as("a 429 is not a failure").isEqualTo(CircuitBreaker.State.CLOSED);
		assertThat(logged()).as("one line for the wait, not one per poll")
			.hasSize(linesWhileWaiting)
			.anyMatch(line -> line.contains("30"));
	}

	/** After retry_after the poll asks again, as it always did. */
	@Test
	void aPollAsksAgainOnceRetryAfterHasPassed() {
		server
			.expect(requestTo(org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates")))
			.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":429,\"parameters\":{\"retry_after\":30}}"));
		server
			.expect(requestTo(org.hamcrest.Matchers.allOf(
					org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates"),
					org.hamcrest.Matchers.containsString("offset=41"))))
			.andRespond(withSuccess("{\"ok\":true,\"result\":[]}", MediaType.APPLICATION_JSON));

		assertThat(client.updates(41)).isEmpty();
		clock.advance(Duration.ofSeconds(29));
		assertThat(client.updates(41)).as("still waiting").isEmpty();
		clock.advance(Duration.ofSeconds(1));
		assertThat(client.updates(41)).as("the wait is over").contains(List.of());

		server.verify();
	}

	/** A 429 without retry_after says nothing about when: it is a failure, as before. */
	@Test
	void aRateLimitWithoutRetryAfterIsAPlainFailure() {
		server
			.expect(ExpectedCount.times(CircuitBreaker.FAILURE_THRESHOLD),
					requestTo(org.hamcrest.Matchers.startsWith("https://api.telegram.org/bot" + TOKEN + "/getUpdates")))
			.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).contentType(MediaType.APPLICATION_JSON)
				.body("{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests\"}"));

		for (int i = 0; i < CircuitBreaker.FAILURE_THRESHOLD; i++) {
			assertThat(client.updates(41)).as("asked again at once").isEmpty();
		}

		assertThat(polls.state()).isEqualTo(CircuitBreaker.State.OPEN);
		server.verify();
	}

	/** Moving time by hand, so a retry_after is waited out without sleeping. */
	private static final class MutableClock extends Clock {

		private Instant now;

		MutableClock(Instant now) {
			this.now = now;
		}

		void advance(Duration by) {
			now = now.plus(by);
		}

		@Override
		public ZoneId getZone() {
			return ZoneId.of("UTC");
		}

		@Override
		public Clock withZone(ZoneId zone) {
			throw new UnsupportedOperationException("the tests only need one zone");
		}

		@Override
		public Instant instant() {
			return now;
		}

	}

	private List<String> logged() {
		List<ILoggingEvent> events;
		// Logback appends under the appender's lock, from any thread.
		synchronized (logs) {
			events = List.copyOf(logs.list);
		}
		return events.stream()
			.flatMap(e -> Stream.concat(
					Stream.of(e.getFormattedMessage(),
							e.getThrowableProxy() == null ? null : e.getThrowableProxy().getMessage()),
					e.getMDCPropertyMap().values().stream()))
			.filter(Objects::nonNull)
			.toList();
	}

}
