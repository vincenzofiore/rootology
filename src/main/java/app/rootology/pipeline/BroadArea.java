package app.rootology.pipeline;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * True for a "place" that is only a part of a country ("al nord", "nel sud Italia",
 * "northern Italy", #148): it has no climate of its own, so no calendar can be read for
 * it, and it is never looked up, since a town may well be called Nord.
 */
final class BroadArea {

	private static final Set<String> PARTS = Set.of("nord", "sud", "centro", "est", "ovest", "settentrione",
			"meridione", "mezzogiorno", "settentrionale", "meridionale", "centrale", "north", "south", "centre",
			"center", "east", "west", "northern", "southern", "central", "eastern", "western");

	private static final Set<String> FILLERS = Set.of("a", "al", "ad", "nel", "nell", "in", "il", "l", "d", "di", "del",
			"dell", "the", "of", "to", "italia", "italy", "italian");

	private BroadArea() {
	}

	static boolean named(String place) {
		if (place == null) {
			return false;
		}
		List<String> words = Arrays.stream(place.toLowerCase(Locale.ROOT).split("[^\\p{L}]+"))
			.filter(word -> !word.isEmpty())
			.toList();
		return words.stream().anyMatch(PARTS::contains)
				&& words.stream().allMatch(word -> PARTS.contains(word) || FILLERS.contains(word));
	}

}
