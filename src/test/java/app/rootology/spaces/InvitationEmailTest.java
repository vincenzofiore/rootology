package app.rootology.spaces;

import app.rootology.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invitations by email (#25), with a real SMTP server (Mailpit) catching what is sent.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class InvitationEmailTest {

	@Autowired
	InvitationService invitations;

	@Autowired
	InvitationRepository repository;

	@Autowired
	SpaceService spaces;

	@Autowired
	SpaceRepository spaceRepository;

	@Value("${rootology.test.mailpit-api}")
	String mailpit;

	@Value("${rootology.base-url}")
	String baseUrl;

	@Value("${rootology.invitations.daily-limit}")
	int dailyLimit;

	private long spaceOf(String login) {
		spaces.signedIn(login);
		return app.rootology.TestSpaces.personal(spaces, login);
	}

	/** The message Mailpit received for this address, waiting for the background send. */
	private JsonNode messageTo(String address) throws InterruptedException {
		RestClient api = RestClient.create(mailpit);
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		while (Instant.now().isBefore(deadline)) {
			JsonNode found = JsonMapper.builder()
				.build()
				.readTree(api.get()
					.uri(u -> u.path("/api/v1/search").queryParam("query", "to:\"" + address + "\"").build())
					.retrieve()
					.body(String.class));
			if (found.path("messages_count").asInt() > 0) {
				String id = found.path("messages").get(0).path("ID").asString();
				return JsonMapper.builder()
					.build()
					.readTree(api.get().uri("/api/v1/message/" + id).retrieve().body(String.class));
			}
			Thread.sleep(250);
		}
		throw new AssertionError("No email to " + address + " within 20 seconds");
	}

	@Test
	void anInvitationIsEmailedInItalianWithItsLink() throws Exception {
		long garden = spaceOf("invmail-ada");
		String token = invitations.create(garden, "invmail-ada", Role.MEMBER, null, " invmail-Bruno@Example.org ");

		JsonNode message = messageTo("invmail-bruno@example.org");

		assertThat(message.path("Subject").asString()).isEqualTo("Invito a \"invmail-ada\" su Rootology");
		assertThat(message.path("Text").asString()).contains("invmail-ada ti invita a unirti")
			.contains(baseUrl + "/invite/" + token)
			.contains("come membro");
		assertThat(message.path("HTML").asString()).contains("href=\"" + baseUrl + "/invite/" + token + "\"");
	}

	@Test
	void onlySomeoneWithTheAddressVerifiedJoinsAndTheAddressIsThenForgotten() {
		long garden = spaceOf("invmail-carla");
		String token = invitations.create(garden, "invmail-carla", Role.GUEST, null, "invmail-dario@example.org");

		assertThat(invitations.preview(token, null).forEmail()).isEqualTo("i***@example.org");
		assertThat(invitations.admits(token, "invmail-dario", Set.of("other@example.org"))).isFalse();
		assertThat(invitations.preview(token, "invmail-dario", Set.of()).refusal()).contains("i***@example.org");
		assertThatThrownBy(() -> invitations.accept(token, "invmail-dario", Set.of()))
			.isInstanceOf(SpaceAccessException.class);

		invitations.accept(token, "invmail-dario", Set.of("invmail-dario@example.org", "d@work.example"));

		// joined as a guest
		assertThat(spaces.canContribute(garden, "invmail-dario")).isFalse();
		assertThat(spaces.isMember(garden, "invmail-dario")).isTrue();
		assertThat(repository.findBySpaceIdOrderByCreatedAtDesc(garden)).allMatch(i -> i.getInvitedEmail() == null);
	}

	@Test
	void anOwnerCreatesAtMostTheDailyLimitOfInvitations() {
		long garden = spaceOf("invmail-elio");
		for (int i = 0; i < dailyLimit; i++) {
			invitations.create(garden, "invmail-elio", Role.MEMBER, null);
		}

		assertThatThrownBy(() -> invitations.create(garden, "invmail-elio", Role.MEMBER, null, "invmail-f@example.org"))
			.isInstanceOf(SpaceAccessException.class)
			.hasMessageContaining(dailyLimit + " invitations");
		assertThatThrownBy(
				() -> invitations.create(spaceOf("invmail-gino"), "invmail-gino", Role.MEMBER, null, "not-an-address"))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void theAddressOfAnExpiredInvitationIsForgotten() {
		long garden = spaceOf("invmail-ines");
		repository.save(new Invitation(spaceRepository.getReferenceById(garden), InvitationService.hash("old"),
				Role.MEMBER, null, "old@example.org", "invmail-ines", Instant.now().minusSeconds(8 * 86400),
				Instant.now().minusSeconds(86400)));

		invitations.create(garden, "invmail-ines", Role.MEMBER, null);

		assertThat(repository.findByTokenHash(InvitationService.hash("old")).orElseThrow().getInvitedEmail()).isNull();
	}

}
