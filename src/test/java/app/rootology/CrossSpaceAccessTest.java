package app.rootology;

import app.rootology.enrichment.KnowledgeEnrichment;
import app.rootology.decision.Intent;
import app.rootology.decision.QueryKind;
import app.rootology.facts.ClimateCells;
import app.rootology.enrichment.ProposalScope;
import app.rootology.facts.Contribution;
import app.rootology.garden.GardenService;
import app.rootology.garden.PlantingMethod;
import app.rootology.garden.PlotKind;
import app.rootology.garden.Soil;
import app.rootology.history.RunHistory;
import app.rootology.pipeline.GardenPipeline;
import app.rootology.pipeline.HumanAnswer;
import app.rootology.pipeline.Question;
import app.rootology.pipeline.RunContext;
import app.rootology.spaces.InvitationService;
import app.rootology.spaces.Role;
import app.rootology.spaces.SpaceService;
import app.rootology.ui.CurrentUser;
import app.rootology.ui.GardenMap;
import app.rootology.ui.GardensView;
import app.rootology.ui.QuestionDialogs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParameters;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Broken access control (#41, OWASP A01): a member of one space tries the ids of another
 * space's gardens, plots, plantings, proposals, invitations, history and escalations, and
 * is refused every time; the other space's data stays as it was.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CrossSpaceAccessTest {

	@Autowired
	app.rootology.notifications.NotificationService notificationService;

	/** The app's clock, fixed by the test configuration (#192). */
	@Autowired
	java.time.Clock clock;

	@Autowired
	SpaceService spaces;

	@Autowired
	GardenService gardens;

	@Autowired
	KnowledgeEnrichment enrichment;

	@Autowired
	app.rootology.garden.CropProposalService proposals;

	@Autowired
	InvitationService invitations;

	@Autowired
	RunHistory history;

	@Autowired
	GardenPipeline pipeline;

	@Autowired
	ClimateCells cells;

	@Autowired
	app.rootology.weather.WeatherService weather;

	@Autowired
	app.rootology.geocoding.GeoNames geoNames;

	String victim;

	String intruder;

	long victimSpace;

	long intruderSpace;

	long garden;

	long plot;

	long planting;

	@BeforeEach
	void twoSpaces() {
		String suffix = Long.toString(System.nanoTime(), 36);
		victim = "victim-" + suffix;
		intruder = "intruder-" + suffix;
		spaces.signedIn(victim);
		spaces.signedIn(intruder);
		victimSpace = app.rootology.TestSpaces.personal(spaces, victim);
		intruderSpace = app.rootology.TestSpaces.personal(spaces, intruder);
		garden = gardens.saveGarden(victimSpace, victim, null, "Victim garden", null, null, null).id();
		plot = gardens.savePlot(victimSpace, victim, garden, null, "A", PlotKind.GROUND, Soil.LOAMY, null).id();
		planting = gardens
			.plant(victimSpace, victim, plot, "tomato", PlantingMethod.SOWN, LocalDate.of(2026, 4, 1), null)
			.id();
	}

	@Test
	void anotherSpacesIdsAreRefusedFromTheIntrudersOwnSpace() {
		// The intruder uses their own space, where they may change things, with the
		// victim's ids.
		assertThatThrownBy(() -> gardens.plots(intruderSpace, intruder, garden))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> gardens.deleteGarden(intruderSpace, intruder, garden))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(
				() -> gardens.savePlot(intruderSpace, intruder, garden, plot, "Mine", PlotKind.GROUND, Soil.CLAY, null))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> gardens.deletePlot(intruderSpace, intruder, plot))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> gardens.plantings(intruderSpace, intruder, plot))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> gardens.endPlanting(intruderSpace, intruder, planting, LocalDate.of(2026, 8, 1)))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> gardens.deletePlanting(intruderSpace, intruder, planting))
			.isInstanceOf(IllegalArgumentException.class);

		long proposal = enrichment
			.propose(victimSpace, victim, ProposalScope.SPACE,
					new Contribution.Alias("tomato", "pomodorino di casa", "it"), null)
			.id();
		assertThatThrownBy(() -> enrichment.withdraw(intruderSpace, intruder, proposal))
			.isInstanceOf(IllegalArgumentException.class);
		assertThat(enrichment.source(intruderSpace, intruder, "proposal-" + proposal)).isEmpty();

		invitations.create(victimSpace, victim, Role.MEMBER, null);
		long invitation = invitations.pending(victimSpace, victim).getFirst().id();
		assertThatThrownBy(() -> invitations.revoke(intruderSpace, intruder, invitation))
			.isInstanceOf(RuntimeException.class);

		// Nothing of the victim's changed.
		assertThat(gardens.plantings(victimSpace, victim, plot)).singleElement()
			.satisfies(p -> assertThat(p.endedOn()).isNull());
		assertThat(enrichment.ofSpace(victimSpace, victim)).hasSize(1);
		assertThat(invitations.pending(victimSpace, victim)).hasSize(1);
	}

	@Test
	void aGardenOfAnotherSpaceIsUnknown() {
		// #56: the garden id from another space is never found, whichever space the
		// person uses it with.
		long otherGarden = gardens.saveGarden(intruderSpace, intruder, null, "Intruder garden", null, null, null).id();

		assertThat(gardens.garden(victimSpace, victim, otherGarden)).isEmpty();
		assertThat(gardens.garden(intruderSpace, intruder, garden)).isEmpty();
		assertThatThrownBy(() -> gardens.garden(victimSpace, intruder, garden)).isInstanceOf(RuntimeException.class);
		// The questions of the victim's garden never show under a garden id of the
		// intruder's space.
		assertThat(pipeline.pending(intruderSpace, garden, intruder)).isEmpty();
		assertThat(history.recent(intruderSpace, garden, intruder)).isEmpty();
	}

	@Test
	void anotherSpacesGardenNeverReachesTheMap() {
		// #66: the map of an overview only ever carries that page's own space, so the
		// intruder's map never
		// shows the victim's garden, and the map refuses to select it.
		long located = gardens
			.saveGarden(victimSpace, victim, null, "Victim map garden", "Milan", new java.math.BigDecimal("45.07"),
					new java.math.BigDecimal("9.19"), "IT")
			.id();
		GardensView intrudersOverview = new GardensView(gardens, geoNames, session(intruder, intruderSpace), cells,
				pipeline, weather, notificationService, org.mockito.Mockito.mock(QuestionDialogs.class),
				"https://tiles.openfreemap.org/styles/liberty", "", clock);
		intrudersOverview.beforeEnter(entering(intruderSpace));
		assertThat(mapIds(intrudersOverview)).doesNotContain(located);
		assertThat(intrudersOverview.map().select(Long.toString(located))).as("and the map refuses to select it")
			.isEmpty();

		GardensView victimsOverview = new GardensView(gardens, geoNames, session(victim, victimSpace), cells, pipeline,
				weather, notificationService, org.mockito.Mockito.mock(QuestionDialogs.class),
				"https://tiles.openfreemap.org/styles/liberty", "", clock);
		victimsOverview.beforeEnter(entering(victimSpace));
		assertThat(victimsOverview.map().select(Long.toString(located))).hasValue(located);
	}

	@Test
	void anotherSpaceIsRefusedOutright() {
		assertThatThrownBy(() -> gardens.gardens(victimSpace, intruder)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> gardens.plots(victimSpace, intruder, garden)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> enrichment.ofSpace(victimSpace, intruder)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> invitations.pending(victimSpace, intruder)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> history.recent(victimSpace, garden, intruder)).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> pipeline.pending(victimSpace, garden, intruder)).isInstanceOf(RuntimeException.class);
		assertThat(enrichment.source(victimSpace, intruder, "proposal-1")).isEmpty();
	}

	/**
	 * #157: the services the space and garden views call with a space or garden id from
	 * the URL refuse a person who is not a member of that space.
	 */
	@Test
	void servicesOfTheSpaceAndGardenViewsRefuseAnotherSpace() {
		// GardensView, GardenHomeView, AreasView and AskView: the garden's own reads.
		assertThatThrownBy(() -> gardens.growingOn(victimSpace, intruder, garden, LocalDate.of(2026, 6, 1)))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThat(gardens.growingOn(intruderSpace, intruder, garden, LocalDate.of(2026, 6, 1))).isEmpty();

		// AreasView: what changes a plot or a planting.
		assertThatThrownBy(() -> gardens.plant(victimSpace, intruder, plot, "tomato", PlantingMethod.SOWN,
				LocalDate.of(2026, 5, 1), null))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> gardens.undoEndPlanting(victimSpace, intruder, planting))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);

		// GardensView and AreasView: editing a garden that belongs to another space, from
		// the intruder's own space.
		assertThatThrownBy(
				() -> gardens.saveGarden(intruderSpace, intruder, garden, "Mine", null, null, null, null, null, null))
			.isInstanceOf(IllegalArgumentException.class);

		// GardenHomeView and GardensView: the weather alerts of the space's gardens.
		assertThat(notificationService.weatherAlerts(intruder, victimSpace, garden, 7)).isEmpty();

		// MembersView: the space's members and their roles.
		assertThatThrownBy(() -> spaces.membersOf(victimSpace, intruder))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> spaces.rename(victimSpace, intruder, "Mine"))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> spaces.changeRole(victimSpace, intruder, victim, Role.GUEST, null))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> spaces.block(victimSpace, intruder, victim, "Mine"))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> spaces.unblock(victimSpace, intruder, victim))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> spaces.leave(victimSpace, intruder, null))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> invitations.create(victimSpace, intruder, Role.MEMBER, null))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);

		// AskView: the waiting questions, the history and the questions themselves.
		assertThatThrownBy(() -> pipeline.pendingInSpace(victimSpace, intruder))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> history.recentInSpace(victimSpace, intruder))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> pipeline.askKnowledgeBase(new Question("audit", "when do I sow tomato?"),
				new RunContext(victimSpace, garden, intruder)))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> pipeline.continueWith(new Question("audit", "when do I sow tomato?"),
				new Intent(QueryKind.GROWING_NOW, "tomato", null), new RunContext(victimSpace, 0, intruder), garden))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> pipeline.respond("no-such-process", victimSpace, garden,
				new HumanAnswer(java.util.List.of("answer"), null, intruder)))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
	}

	/**
	 * #157: the services the history and knowledge views call with a space or garden id
	 * from the URL refuse a person who is not a member of that space.
	 */
	@Test
	void servicesOfTheHistoryAndKnowledgeViewsRefuseAnotherSpace() {
		// EscalationView, KnowledgeView and ProposalsView: the garden from the URL.
		assertThatThrownBy(() -> gardens.garden(victimSpace, intruder, garden))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> gardens.plots(victimSpace, intruder, garden))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);

		// KnowledgeView: the space's proposals, proposing one, withdrawing it.
		assertThatThrownBy(() -> enrichment.ofSpace(victimSpace, intruder))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> enrichment.propose(victimSpace, intruder, ProposalScope.SPACE,
				new Contribution.Alias("tomato", "pomodorino di casa", "it"), null))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		long proposal = enrichment
			.propose(victimSpace, victim, ProposalScope.SPACE,
					new Contribution.Alias("tomato", "pomodorino di casa", "it"), null)
			.id();
		assertThatThrownBy(() -> enrichment.withdraw(victimSpace, intruder, proposal))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);

		// ProposalsView: the proposals of a garden, and the question behind them.
		assertThatThrownBy(() -> proposals.propose(victimSpace, intruder, garden, java.time.Month.APRIL,
				java.util.List.of(app.rootology.garden.CropProposalRule.Goal.VARIETY)))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
		assertThatThrownBy(() -> pipeline.propose(new Question("proposal", "what grows in the first area?"),
				new Intent(QueryKind.PROPOSE_IN_AREA, "A", null, "en", "APRIL", null, null,
						java.util.List.of("VARIETY")),
				new RunContext(victimSpace, garden, intruder)))
			.isInstanceOf(app.rootology.spaces.SpaceAccessException.class);
	}

	/**
	 * A signed-in person of one space: the UI's own session object, without a Vaadin
	 * session (#66).
	 */
	private CurrentUser session(String login, long spaceId) {
		CurrentUser user = org.mockito.Mockito.mock(CurrentUser.class);
		org.mockito.Mockito.when(user.login()).thenReturn(login);
		org.mockito.Mockito.when(user.memberOf(spaceId)).thenReturn(true);
		org.mockito.Mockito.when(user.canContribute(spaceId)).thenReturn(true);
		org.mockito.Mockito.when(user.spaces()).thenReturn(spaces.spacesOf(login));
		return user;
	}

	/**
	 * The garden ids behind the map's markers, as the browser would receive them (#66).
	 */
	private static java.util.List<Long> mapIds(GardensView view) {
		java.util.List<GardenMap.Group> groups = view.map()
			.getElement()
			.getPropertyBean("groups", new tools.jackson.core.type.TypeReference<java.util.List<GardenMap.Group>>() {
			});
		return groups.stream().flatMap(group -> group.gardens().stream()).map(pin -> Long.parseLong(pin.id())).toList();
	}

	private static BeforeEnterEvent entering(long spaceId) {
		BeforeEnterEvent event = org.mockito.Mockito.mock(BeforeEnterEvent.class);
		org.mockito.Mockito.when(event.getRouteParameters())
			.thenReturn(new RouteParameters(java.util.Map.of("spaceId", String.valueOf(spaceId))));
		org.mockito.Mockito.when(event.getLocation()).thenReturn(new Location("spaces/" + spaceId + "/gardens"));
		return event;
	}

}
