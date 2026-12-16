package app.rootology.spaces;

import app.rootology.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class InvitationServiceTest {

	@Autowired
	InvitationService invitations;

	@Autowired
	SpaceService spaces;

	@Autowired
	InvitationRepository repository;

	@Autowired
	SpaceRepository spaceRepository;

	private long spaceOf(String owner) {
		spaces.signedIn(owner);
		return app.rootology.TestSpaces.personal(spaces, owner);
	}

	@Test
	void anInvitedPersonJoinsOnceAndTheLinkIsUsedUp() {
		long garden = spaceOf("inv-olga");
		String token = invitations.create(garden, "inv-olga", Role.MEMBER, null);

		assertThat(invitations.admits(token, "inv-pat", java.util.Set.of())).isTrue();
		assertThat(invitations.accept(token, "inv-Pat")).isEqualTo(garden);

		assertThat(spaces.isMember(garden, "inv-pat")).isTrue();
		assertThat(invitations.preview(token, "inv-quinn").refusal()).isEqualTo("This invitation was already used");
		assertThatThrownBy(() -> invitations.accept(token, "inv-quinn")).isInstanceOf(SpaceAccessException.class);
		assertThat(invitations.pending(garden, "inv-olga")).isEmpty();
	}

	@Test
	void anInvitationSaysWhetherItNamesAGitHubLogin() {
		long garden = spaceOf("inv-uma");
		String forAnyone = invitations.create(garden, "inv-uma", Role.MEMBER, null);
		String forLogin = invitations.create(garden, "inv-uma", Role.MEMBER, "only-this-one");
		String forEmail = invitations.create(garden, "inv-uma", Role.MEMBER, null, "someone@example.org");

		assertThat(invitations.boundToLogin(forAnyone)).isFalse();
		assertThat(invitations.boundToLogin(forLogin)).isTrue();
		assertThat(invitations.boundToLogin(forEmail)).isFalse();
		assertThat(invitations.boundToLogin("no-such-token")).isFalse();
		assertThat(invitations.boundToLogin(null)).isFalse();
	}

	@Test
	void onlyTheHashOfTheTokenIsStored() {
		long garden = spaceOf("inv-rita");
		String token = invitations.create(garden, "inv-rita", Role.MEMBER, null);

		assertThat(repository.findAll()).noneMatch(i -> token.equals(ReflectionAccess.tokenHash(i)));
		assertThat(repository.findByTokenHash(InvitationService.hash(token))).isPresent();
	}

	@Test
	void aRestrictedInvitationAdmitsOnlyThatAccount() {
		long garden = spaceOf("inv-sam");
		String token = invitations.create(garden, "inv-sam", Role.MEMBER, "inv-Tina");

		assertThat(invitations.admits(token, "inv-uma", java.util.Set.of())).isFalse();
		assertThat(invitations.admits(token, "inv-tina", java.util.Set.of())).isTrue();
	}

	@Test
	void revokedExpiredAndUnknownInvitationsAreRefused() {
		long garden = spaceOf("inv-vic");
		String revoked = invitations.create(garden, "inv-vic", Role.MEMBER, null);
		long revokedId = invitations.pending(garden, "inv-vic").getFirst().id();
		invitations.revoke(garden, "inv-vic", revokedId);

		String expired = "expired-token";
		repository.save(new Invitation(spaceRepository.getReferenceById(garden), InvitationService.hash(expired),
				Role.MEMBER, null, null, "inv-vic", Instant.now().minusSeconds(3600), Instant.now().minusSeconds(60)));

		assertThat(invitations.preview(revoked, "inv-walt").refusal()).isEqualTo("This invitation was revoked");
		assertThat(invitations.preview(expired, "inv-walt").refusal()).isEqualTo("This invitation has expired");
		assertThat(invitations.preview("no-such-token", "inv-walt").refusal())
			.isEqualTo("This invitation does not exist");
	}

	@Test
	void onlyOwnersCreateOrSeeInvitations() {
		long garden = spaceOf("inv-xena");
		String token = invitations.create(garden, "inv-xena", Role.MEMBER, null);
		invitations.accept(token, "inv-yuri");

		assertThatThrownBy(() -> invitations.create(garden, "inv-yuri", Role.MEMBER, null))
			.isInstanceOf(SpaceAccessException.class);
		assertThatThrownBy(() -> invitations.pending(garden, "inv-yuri")).isInstanceOf(SpaceAccessException.class);
	}

	/** Reads the stored hash without widening the entity's API. */
	static final class ReflectionAccess {

		static String tokenHash(Invitation invitation) {
			try {
				var field = Invitation.class.getDeclaredField("tokenHash");
				field.setAccessible(true);
				return (String) field.get(invitation);
			}
			catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}

	}

}
