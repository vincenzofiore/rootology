package app.rootology.facts;

import app.rootology.facts.CuratedKnowledge.WindowRow;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The sowing, planting and harvest windows of a site (#62): the curated central-Italy
 * windows of Vasto, moved by {@link FrostShiftRule} to the site's own frost dates.
 * Nothing is read from Neo4j: the calendars are a rule on the curated files.
 *
 * <p>
 * A garden's profile applies to every garden with coordinates, in central Italy too: the
 * curated rows are Vasto's, the base of the derivation, not those of an area.
 */
@org.springframework.stereotype.Component
public class ClimateWindows {

	/**
	 * A window as a site has it, and whether a rule derived it or the curated file
	 * declares it.
	 */
	public record ClimateWindow(WindowRow window, boolean derived) {
	}

	private final List<WindowRow> curated;

	private final Map<String, String> groups;

	private final CropCatalog crops;

	private final KnowledgeGraph knowledge;

	public ClimateWindows(CropCatalog crops, KnowledgeGraph knowledge) {
		this.crops = crops;
		this.knowledge = knowledge;
		CuratedKnowledge read = CuratedKnowledgeReader.read(crops);
		this.curated = read.windows();
		this.groups = crops.all().stream().collect(Collectors.toMap(Crop::id, Crop::frostGroup));
	}

	/** The windows of a crop at a site. */
	public List<ClimateWindow> windows(String cropId, SiteProfile site) {
		return windows(site).stream().filter(w -> w.window().cropId().equals(cropId)).toList();
	}

	/**
	 * Every window of a site: the curated rows at Vasto itself, which are its own and not
	 * an inference, the derived ones anywhere else.
	 */
	public List<ClimateWindow> windows(SiteProfile site) {
		if (site == null) {
			return List.of();
		}
		if (site.reference()) {
			return curated.stream().map(w -> new ClimateWindow(w, false)).toList();
		}
		return derivedWindows(site).stream().map(i -> new ClimateWindow(i.window(), true)).toList();
	}

	/**
	 * The curated windows, the calendars a rule such as pest-shift-v1 moves (#162).
	 */
	public List<WindowRow> curatedWindows() {
		return curated;
	}

	/**
	 * The windows the site's frost dates derive from the curated ones (frost-shift-v1);
	 * empty without a site.
	 */
	public List<FrostShiftRule.InferredWindow> derivedWindows(SiteProfile site) {
		return site == null ? List.of() : FrostShiftRule.infer(curated, groups, site);
	}

	/**
	 * The sowing, planting and harvest months of a crop at a site, as facts (crop,
	 * sowIn|seedbedIn|transplantIn|plantIn|harvestIn, MONTH) named as the question named
	 * it. Derived facts keep the rule in derivedBy and the sources of the site; curated
	 * ones keep their own source. Empty when the crop is unknown.
	 */
	public List<SourcedFact> windowFacts(String name, SiteProfile site, Long spaceId) {
		if (site == null) {
			return List.of();
		}
		return knowledge.resolve(name, spaceId)
			.map(crop -> KnowledgeGraph.dedup(windows(crop.id(), site).stream()
				.flatMap(w -> KnowledgeGraph.months(w.window().fromMonth(), w.window().toMonth())
					.stream()
					.map(m -> new SourcedFact(
							new Fact(name.trim(), KnowledgeGraph.predicate(w.window().activity()),
									KnowledgeGraph.MONTHS.get(m - 1)),
							sources(w, site), w.derived() ? FrostShiftRule.ID : null)))
				.toList()))
			.orElse(List.of());
	}

	/**
	 * The food crops that can be sown or planted in a month at a site, as facts (crop,
	 * sowIn|seedbedIn|transplantIn|plantIn, MONTH), named in the given language ("it" for
	 * Italian, otherwise English). Service plants and green manures are left out (#140).
	 */
	public List<SourcedFact> sowingFacts(String month, SiteProfile site, String language) {
		int m = KnowledgeGraph.MONTHS.indexOf(month) + 1;
		if (m == 0 || site == null) {
			return List.of();
		}
		boolean italian = "it".equalsIgnoreCase(language);
		List<ClimateWindow> all = windows(site);
		List<SourcedFact> facts = new ArrayList<>();
		for (Crop crop : crops.all()) {
			// Service plants and green manures are not food (#140): their own calendar
			// answers, this question does not.
			if (crop.service()) {
				continue;
			}
			for (ClimateWindow w : all) {
				if (!w.window().cropId().equals(crop.id())
						|| !Set.of("SOW", "SOW_SEEDBED", "PLANT", "TRANSPLANT").contains(w.window().activity())
						|| !KnowledgeGraph.months(w.window().fromMonth(), w.window().toMonth()).contains(m)) {
					continue;
				}
				facts.add(new SourcedFact(
						new Fact(italian ? crop.italianName() : crop.englishName(),
								KnowledgeGraph.predicate(w.window().activity()), month),
						sources(w, site), w.derived() ? FrostShiftRule.ID : null));
			}
		}
		return KnowledgeGraph.dedup(facts);
	}

	/**
	 * The sources of a window: the site's own for a derived one, the curated file's for a
	 * declared one.
	 */
	public static List<String> sources(ClimateWindow w, SiteProfile site) {
		if (!w.derived()) {
			return List.of(w.window().source());
		}
		Set<String> sources = new LinkedHashSet<>();
		sources.add(w.window().source());
		sources.addAll(site.sources());
		return List.copyOf(sources);
	}

}
