package app.rootology.roles;

import app.rootology.TestcontainersConfiguration;
import app.rootology.spaces.SpaceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RoleServiceTest {

	@Autowired
	RoleService roles;

	@Autowired
	RoleGrantRepository grants;

	@Autowired
	SpaceService spaces;

	/** The first admin, inserted by hand as in docs/operations.md. */
	@BeforeEach
	void firstAdmin() {
		spaces.signedIn("role-root");
		if (!grants.existsByGithubLoginAndRoleAndRevokedAtIsNull("role-root", AppRole.ADMIN)) {
			grants.save(new RoleGrant("role-root", AppRole.ADMIN, "manual", Instant.now()));
		}
	}

	@Test
	@WithMockUser(username = "role-nina")
	void onlyAnAdminManagesRoles() {
		spaces.signedIn("role-nina");

		assertThatThrownBy(() -> roles.grant("role-nina", "role-nina", AppRole.QA))
			.isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> roles.revoke("role-nina", "role-root", AppRole.ADMIN))
			.isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> roles.people("role-nina")).isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> roles.history("role-nina")).isInstanceOf(AccessDeniedException.class);
	}

	@Test
	@WithMockUser(username = "role-root", roles = "ADMIN")
	void anAdminGrantsAndRevokesWithHistory() {
		spaces.signedIn("role-quinn");
		spaces.signedIn("role-nina");

		roles.grant("role-root", "Role-Quinn", AppRole.QA);
		assertThat(roles.rolesOf("role-quinn")).containsExactly(AppRole.QA);
		assertThat(roles.people("role-root")).containsEntry("role-quinn", EnumSet.of(AppRole.QA))
			.containsEntry("role-nina", EnumSet.noneOf(AppRole.class))
			.containsEntry("role-root", EnumSet.of(AppRole.ADMIN));
		assertThatThrownBy(() -> roles.grant("role-root", "role-quinn", AppRole.QA))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> roles.grant("role-root", "stranger", AppRole.QA))
			.isInstanceOf(IllegalArgumentException.class);

		roles.revoke("role-root", "role-quinn", AppRole.QA);
		assertThat(roles.rolesOf("role-quinn")).isEmpty();
		roles.grant("role-root", "role-quinn", AppRole.QA);

		assertThat(roles.rolesOf("role-quinn")).as("granted again after a revocation").containsExactly(AppRole.QA);
		assertThat(roles.history("role-root")).filteredOn(g -> g.githubLogin().equals("role-quinn"))
			.extracting(RoleGrantView::grantedBy, RoleGrantView::revokedBy)
			.containsExactly(org.assertj.core.groups.Tuple.tuple("role-root", null),
					org.assertj.core.groups.Tuple.tuple("role-root", "role-root"));
	}

	@Test
	@WithMockUser(username = "role-ada", roles = "ADMIN")
	void theLastAdminStays() {
		spaces.signedIn("role-ada");
		roles.grant("role-root", "role-ada", AppRole.ADMIN);
		// The test database is shared (docs/testing.md): other tests may leave admins of
		// their own, so ada
		// becomes the last one by revoking every other, and gives them back at the end.
		List<String> others = roles.people("role-ada")
			.entrySet()
			.stream()
			.filter(e -> e.getValue().contains(AppRole.ADMIN) && !e.getKey().equals("role-ada"))
			.map(java.util.Map.Entry::getKey)
			.toList();
		others.forEach(login -> roles.revoke("role-ada", login, AppRole.ADMIN));
		try {
			assertThatThrownBy(() -> roles.revoke("role-ada", "role-ada", AppRole.ADMIN))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("at least one admin");
			assertThat(roles.rolesOf("role-ada")).contains(AppRole.ADMIN);
		}
		finally {
			// root among them; an admin another test wrote straight into the table, with
			// no account, stays revoked
			others.stream()
				.filter(spaces.people()::contains)
				.forEach(login -> roles.grant("role-ada", login, AppRole.ADMIN));
		}
	}

}
