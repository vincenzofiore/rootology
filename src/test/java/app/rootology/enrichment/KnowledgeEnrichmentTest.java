package app.rootology.enrichment;

import app.rootology.TestcontainersConfiguration;
import app.rootology.facts.Contribution.Alias;
import app.rootology.facts.Contribution.Host;
import app.rootology.facts.Contribution.Pair;
import app.rootology.facts.KnowledgeContributions;
import app.rootology.facts.KnowledgeGraph;
import app.rootology.facts.KnowledgeGraph.CropPair;
import app.rootology.facts.KnowledgeGraph.Entity;
import app.rootology.facts.KnowledgeGraphLoaded;
import app.rootology.spaces.SpaceAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import app.rootology.spaces.SpaceService;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.Driver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class KnowledgeEnrichmentTest {

	@Autowired
	KnowledgeEnrichment enrichment;

	@Autowired
	KnowledgeContributions contributions;

	@Autowired
	KnowledgeGraph knowledge;

	@Autowired
	SpaceService spaces;

	@Autowired
	Driver driver;

	@Autowired
	ApplicationEventPublisher events;

	/**
	 * The personal space of the login: a login may belong to other spaces other tests
	 * made.
	 */
	private long spaceOf(String login) {
		spaces.signedIn(login);
		return spaces.spacesOf(login)
			.stream()
			.filter(app.rootology.spaces.SpaceSummary::personal)
			.findFirst()
			.orElseThrow()
			.id();
	}

	@Test
	void aSpaceFactAppliesAtOnceButOnlyToItsSpace() {
		long mine = spaceOf("ke-sara");
		long theirs = spaceOf("ke-tom");
		Pair pair = new Pair("chili-pepper", "eggplant", "COMPANION", "Same bed, no trouble so far");

		ProposalSummary added = enrichment.propose(mine, "ke-sara", ProposalScope.SPACE, pair, null);

		assertThat(added.status()).isEqualTo(ProposalStatus.APPROVED);
		assertThat(added.reviewedBy()).isNull();
		assertThat(contributions.problems(pair, mine)).containsExactly("this pair is already declared");
		assertThat(contributions.problems(pair, theirs)).isEmpty();
		assertThat(contributions.problems(pair, null)).isEmpty();
		assertThat(knowledge.pairsOf("chili-pepper")).extracting(CropPair::partnerId).doesNotContain("eggplant");
		assertThat(enrichment.ofSpace(mine, "ke-sara")).extracting(ProposalSummary::id).containsExactly(added.id());
		assertThatThrownBy(() -> enrichment.ofSpace(mine, "ke-tom")).isInstanceOf(SpaceAccessException.class);
		assertThatThrownBy(() -> enrichment.propose(mine, "ke-tom", ProposalScope.SPACE, pair, null))
			.isInstanceOf(SpaceAccessException.class);
	}

	@Test
	@WithMockUser(username = "ke-cora", roles = "CURATOR")
	void aGlobalFactNeedsACitationAndACurator() {
		long space = spaceOf("ke-ugo");
		Alias alias = new Alias("tomato", "Pummarola", "it");

		assertThatThrownBy(() -> enrichment.propose(space, "ke-ugo", ProposalScope.GLOBAL, alias, " "))
			.isInstanceOf(InvalidProposalException.class)
			.hasMessageContaining("needs a cited source");
		ProposalSummary proposed = enrichment.propose(space, "ke-ugo", ProposalScope.GLOBAL, alias,
				"Neapolitan dialect, https://it.wikipedia.org/wiki/Lingua_napoletana");
		assertThat(proposed.status()).isEqualTo(ProposalStatus.PENDING);
		assertThat(knowledge.resolve("pummarola")).isEmpty();

		assertThat(enrichment.pending("ke-cora")).extracting(ProposalSummary::id).contains(proposed.id());

		ProposalSummary approved = enrichment.approve("KE-CORA", proposed.id(), "fine");

		assertThat(approved.status()).isEqualTo(ProposalStatus.APPROVED);
		assertThat(approved.reviewedBy()).isEqualTo("ke-cora");
		assertThat(knowledge.resolve("Pummarola")).map(Entity::id).contains("tomato");
		assertThat(contributions.problems(new Alias("basil", "pummarola", "it"), null))
			.containsExactly("\"pummarola\" already names tomato");
		assertThatThrownBy(() -> enrichment.reject("ke-cora", proposed.id(), null))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	@WithMockUser(username = "ke-ugo")
	void onlyACuratorReviews() {
		long space = spaceOf("ke-ugo");
		ProposalSummary proposed = enrichment.propose(space, "ke-ugo", ProposalScope.GLOBAL,
				new Alias("basil", "basilico genovese", "it"), "Seed catalogue");

		assertThatThrownBy(() -> enrichment.pending("ke-ugo")).isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> enrichment.approve("ke-ugo", proposed.id(), null))
			.isInstanceOf(AccessDeniedException.class);
		assertThatThrownBy(() -> enrichment.reject("ke-ugo", proposed.id(), null))
			.isInstanceOf(AccessDeniedException.class);
	}

	@Test
	@WithMockUser(username = "ke-cora", roles = "CURATOR")
	void aRejectedProposalStaysInTheHistoryAndChangesNothing() {
		long space = spaceOf("ke-vera");
		Pair pair = new Pair("zucchini", "cucumber", "ANTAGONIST", "Compete for space");
		ProposalSummary proposed = enrichment.propose(space, "ke-vera", ProposalScope.GLOBAL, pair,
				"My own beds, 2025");

		ProposalSummary rejected = enrichment.reject("ke-cora", proposed.id(),
				"Personal experience: keep it in your space");

		assertThat(rejected.status()).isEqualTo(ProposalStatus.REJECTED);
		assertThat(enrichment.ofSpace(space, "ke-vera")).singleElement()
			.extracting(ProposalSummary::reviewNote)
			.isEqualTo("Personal experience: keep it in your space");
		assertThat(knowledge.pairsOf("zucchini")).extracting(CropPair::partnerId).doesNotContain("cucumber");
	}

	@Test
	@WithMockUser(username = "ke-cora", roles = "CURATOR")
	void aMemberWithdrawsASpaceFactButNotAnApprovedGlobalOne() {
		long space = spaceOf("ke-xena");
		Pair pair = new Pair("garlic", "lettuce", "ANTAGONIST", "Lettuce did badly next to garlic");
		ProposalSummary added = enrichment.propose(space, "ke-xena", ProposalScope.SPACE, pair, null);
		assertThat(contributions.problems(pair, space)).isNotEmpty();

		ProposalSummary withdrawn = enrichment.withdraw(space, "ke-xena", added.id());

		assertThat(withdrawn.status()).isEqualTo(ProposalStatus.WITHDRAWN);
		assertThat(withdrawn.withdrawnBy()).isEqualTo("ke-xena");
		assertThat(contributions.problems(pair, space)).isEmpty();
		assertThatThrownBy(() -> enrichment.withdraw(space, "ke-xena", added.id()))
			.isInstanceOf(IllegalStateException.class);

		ProposalSummary global = enrichment.propose(space, "ke-xena", ProposalScope.GLOBAL,
				new Alias("pea", "pisello nano", "it"), "Seed catalogue");
		enrichment.approve("ke-cora", global.id(), null);
		assertThatThrownBy(() -> enrichment.withdraw(space, "ke-xena", global.id()))
			.isInstanceOf(IllegalStateException.class);
		assertThat(enrichment.source(space, "ke-xena", "proposal-" + global.id())).isPresent();
		assertThat(enrichment.source(space, "ke-xena", "proposal-" + added.id())).isEmpty();
		assertThat(enrichment.source(space, "ke-xena", "cornell-1999")).isEmpty();
	}

	@Test
	void aGuestSeesTheProposalsButDoesNotPropose() {
		long space = spaceOf("ke-rosa");
		spaces.signedIn("ke-sid");
		spaces.addMember(space, "ke-rosa", "ke-sid", app.rootology.spaces.Role.GUEST);
		Pair pair = new Pair("basil", "rocket", "COMPANION", "Fine together");
		ProposalSummary added = enrichment.propose(space, "ke-rosa", ProposalScope.SPACE, pair, null);

		assertThat(enrichment.ofSpace(space, "ke-sid")).extracting(ProposalSummary::id).containsExactly(added.id());
		assertThatThrownBy(() -> enrichment.propose(space, "ke-sid", ProposalScope.SPACE,
				new Pair("basil", "sage", "COMPANION", "x"), null))
			.isInstanceOf(SpaceAccessException.class);
		assertThatThrownBy(() -> enrichment.withdraw(space, "ke-sid", added.id()))
			.isInstanceOf(SpaceAccessException.class);
	}

	@Test
	void proposalsFollowTheCuratedRules() {
		assertThat(contributions.problems(new Pair("potato", "cucumber", "COMPANION", "x"), null))
			.containsExactly("this pair is already declared as antagonist");
		assertThat(contributions.problems(new Pair("tomato", "tomato", "FRIEND", " "), null))
			.contains("a crop cannot pair with itself", "an effect must have 1 to 300 characters")
			.anyMatch(p -> p.startsWith("relation must be one of"));
		assertThat(contributions.problems(new Pair("mango", "tomato", "COMPANION", "x"), null))
			.containsExactly("unknown crop mango");
		assertThat(contributions.problems(new Host("LPTNDE", "tomato", 5, 8), null))
			.containsExactly("this organism is already declared on this crop");
		assertThat(contributions.problems(new Host("XXXXXX", "tomato", 0, 13), null)).containsExactly(
				"unknown organism XXXXXX", "month 0 is not between 1 and 12", "month 13 is not between 1 and 12");
		assertThat(contributions.problems(new Alias("tomato", "Pomodoro", "fr"), null))
			.containsExactly("\"Pomodoro\" is already a name of tomato", "language must be one of [it, en], not fr");
	}

	@Test
	void approvedFactsComeBackWhenTheGraphIsRebuilt() {
		long space = spaceOf("ke-walt");
		Host host = new Host("PIERBR", "breadfruit", 5, 9);
		assertThat(contributions.problems(host, space)).containsExactly("unknown crop breadfruit");
		Host onRocket = new Host("PIERBR", "rocket", 5, 9);
		enrichment.propose(space, "ke-walt", ProposalScope.SPACE, onRocket, null);
		assertThat(contributions.problems(onRocket, space)).isNotEmpty();

		try (var session = driver.session()) {
			session.executeWrite(tx -> tx.run("MATCH ()-[r]->() WHERE r.proposalId IS NOT NULL DELETE r").consume());
			session
				.executeWrite(tx -> tx.run("MATCH (a:Alias) WHERE a.proposalId IS NOT NULL DETACH DELETE a").consume());
		}
		assertThat(contributions.problems(onRocket, space)).isEmpty();

		events.publishEvent(new KnowledgeGraphLoaded());

		assertThat(contributions.problems(onRocket, space))
			.containsExactly("this organism is already declared on this crop");
	}

}
