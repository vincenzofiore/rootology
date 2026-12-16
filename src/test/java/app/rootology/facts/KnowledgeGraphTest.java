package app.rootology.facts;

import app.rootology.TestcontainersConfiguration;
import app.rootology.facts.KnowledgeGraph.Affecting;
import app.rootology.facts.KnowledgeGraph.CropPair;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The knowledge base loaded into Neo4j at startup, next to (and apart from) the suite's
 * dataset.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class KnowledgeGraphTest {

	@Autowired
	KnowledgeGraph knowledge;

	@Autowired
	ClimateWindows climate;

	@Autowired
	ClimateCells cells;

	@Test
	void holdsTheCuratedKnowledge() {
		assertThat(knowledge.count("Crop")).isEqualTo(122);
		assertThat(knowledge.count("Family")).isEqualTo(33);
		assertThat(knowledge.count("Organism")).isEqualTo(24);
		// Only the curated windows, Vasto's (#62, #148): the others are derived.
		assertThat(knowledge.count("Window")).isEqualTo(345);
		assertThat(knowledge.count("Source")).isEqualTo(41);
	}

	@Test
	void knowsWhichTemperatureKillsYoungPlants() {
		assertThat(knowledge.killingTemperatures()).containsEntry("garlic", -5.0)
			.containsEntry("lettuce", 0.0)
			.doesNotContainKey("tomato");
	}

	@Test
	void pairsKeepTheirEvidenceAndSourcesAndAreNeverReversed() {
		assertThat(knowledge.pairsOf("tomato"))
			.contains(new CropPair("tomato", "basil", "COMPANION",
					"Less whitefly when combined with insect nets; basil alone not shown", "study",
					java.util.List.of("agronet-basil-2016", "cornell-1999")))
			.anySatisfy(p -> {
				assertThat(p.partnerId()).isEqualTo("potato");
				assertThat(p.relation()).isEqualTo("ANTAGONIST");
				assertThat(p.evidence()).isEqualTo("extension");
			});
		assertThat(knowledge.pairsOf("basil")).extracting(CropPair::partnerId).doesNotContain("tomato");
	}

	@Test
	void aPluralNameFindsItsCrop() {
		// Questions say "i pomodori": the catalog names "Pomodoro" (#108).
		assertThat(knowledge.resolve("pomodori")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("tomato");
		assertThat(knowledge.resolve("Fave")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("broad-bean");
		assertThat(knowledge.resolve("lattughe")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("lettuce");
		assertThat(knowledge.resolve("peperoni")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("sweet-pepper");
		assertThat(knowledge.resolve("tomatoes")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("tomato");
		assertThat(knowledge.resolve("pomodori").orElseThrow().italian()).isTrue();
		// The plant's form around the name (#139): "fig tree", "albero di fico", "piante
		// di limoni".
		// A pest's common names (#140), and their plurals through the singular forms.
		assertThat(knowledge.resolve("lumache")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("DERORE");
		assertThat(knowledge.resolve("Tuta absoluta")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("GNORAB");
		assertThat(knowledge.resolve("ferretti")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("1AGRIG");
		assertThat(knowledge.resolve("fig tree")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("fig");
		assertThat(knowledge.resolve("albero di fico")).get().extracting(KnowledgeGraph.Entity::id).isEqualTo("fig");
		assertThat(knowledge.resolve("piante di limoni")).get()
			.extracting(KnowledgeGraph.Entity::id)
			.isEqualTo("lemon");
		assertThat(knowledge.resolve("albero dell’olivo")).get()
			.extracting(KnowledgeGraph.Entity::id)
			.isEqualTo("olive");
		assertThat(climate.windowFacts("pomodori", FrostSeasonRule.vasto(cells), null)).isNotEmpty()
			.allSatisfy(f -> assertThat(f.fact().subject()).isEqualTo("pomodori"));
		assertThat(knowledge.resolve("cavalli")).isEmpty();
	}

	@Test
	void theCalendarsAreDerivedFromTheSiteProfile() {
		// Vasto: its own curated windows, not an inference.
		assertThat(climate.windowFacts("tomato", FrostSeasonRule.vasto(cells), null)).contains(
				new SourcedFact(new Fact("tomato", "seedbedIn", "FEBRUARY"), java.util.List.of("rootology-editorial")),
				new SourcedFact(new Fact("tomato", "transplantIn", "APRIL"), java.util.List.of("rootology-editorial")),
				new SourcedFact(new Fact("tomato", "harvestIn", "AUGUST"), java.util.List.of("rootology-editorial")));
		// Milan derives tomato with the rule and the site's sources.
		SiteProfile milan = cells.nearest(45.46, 9.19).map(cell -> FrostSeasonRule.profile(cell, null)).orElseThrow();
		assertThat(climate.windowFacts("tomato", milan, null))
			.contains(new SourcedFact(new Fact("tomato", "transplantIn", "APRIL"),
					java.util.List.of("rootology-editorial", "agera5", "copernicus-dem-90m"), FrostShiftRule.ID));
		// Milan's own cell: the tomato transplant does not move (first safe month April,
		// field starts April).
		assertThat(climate.windowFacts("tomato", milan, null))
			.filteredOn(f -> f.fact().predicate().equals("transplantIn"))
			.extracting(SourcedFact::fact)
			.contains(new Fact("tomato", "transplantIn", "APRIL"));
		// The site decides the months, also where an old row said "February in the north"
		// (#148).
		assertThat(climate.windowFacts("Fava", milan, null)).filteredOn(f -> f.fact().predicate().equals("sowIn"))
			.isNotEmpty()
			.allSatisfy(f -> assertThat(f.derivedBy()).isEqualTo(FrostShiftRule.ID))
			.extracting(f -> f.fact().object())
			.doesNotContain("FEBRUARY");
		assertThat(KnowledgeGraph.months(11, 2)).containsExactly(11, 12, 1, 2);
	}

	@Test
	void factsAboutACropUseTheQuestionsNameAndKeepTheirSources() {
		assertThat(knowledge.factsAbout("tomato"))
			.contains(
					new SourcedFact(new Fact("tomato", "companionOf", "Basil"),
							java.util.List.of("agronet-basil-2016", "cornell-1999")),
					new SourcedFact(new Fact("tomato", "antagonistOf", "Potato"),
							java.util.List.of("purdue-bp80", "cornell-1999")),
					new SourcedFact(new Fact("Late blight", "affects", "tomato"),
							java.util.List.of("rootology-editorial", "eppo-codes")))
			.extracting(SourcedFact::fact)
			.contains(new Fact("Late blight", "activeInSeason", "SUMMER"));
		assertThat(knowledge.factsAbout("Pomodoro")).extracting(SourcedFact::fact)
			.contains(new Fact("Pomodoro", "companionOf", "Basilico"));
		assertThat(knowledge.factsAbout("Papaya")).isEmpty();
		assertThat(knowledge.factsAbout("tomato", "it")).extracting(SourcedFact::fact)
			.contains(new Fact("tomato", "companionOf", "Basilico"),
					new Fact("Peronospora del pomodoro e della patata", "affects", "tomato"));
	}

	@Test
	void factsAboutAPestGiveItsSeasonsAndHosts() {
		assertThat(knowledge.factsAbout("Carrot fly")).extracting(SourcedFact::fact)
			.contains(new Fact("Carrot fly", "activeInSeason", "SPRING"),
					new Fact("Carrot fly", "activeInSeason", "SUMMER"),
					new Fact("Carrot fly", "activeInSeason", "AUTUMN"), new Fact("Carrot fly", "affects", "Carrot"))
			.doesNotContain(new Fact("Carrot fly", "activeInSeason", "WINTER"));
		assertThat(KnowledgeGraph.seasons(10, 2)).containsExactly("WINTER", "AUTUMN");
	}

	@Test
	void sowingFactsListWhatCanBeSownInAMonth() {
		assertThat(climate.sowingFacts("MARCH", FrostSeasonRule.vasto(cells), "it")).extracting(SourcedFact::fact)
			.contains(new Fact("Pomodoro", "seedbedIn", "MARCH"), new Fact("Patata", "plantIn", "MARCH"))
			.doesNotContain(new Fact("Zucchina", "sowIn", "MARCH"));
		assertThat(climate.sowingFacts("NOT-A-MONTH", FrostSeasonRule.vasto(cells), "en")).isEmpty();
	}

	@Test
	void pestsAreActiveOnlyInTheirMonths() {
		assertThat(knowledge.affecting("carrot", 5)).extracting(Affecting::organismId).contains("PSILRO");
		assertThat(knowledge.affecting("carrot", 7)).extracting(Affecting::organismId).doesNotContain("PSILRO");
		assertThat(knowledge.affecting("tomato", 8)).extracting(Affecting::organismId)
			.contains("PHYTIN", "GNORAB", "TRIAVA");
	}

}
