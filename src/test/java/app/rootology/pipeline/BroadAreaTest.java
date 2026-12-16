package app.rootology.pipeline;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class BroadAreaTest {

	@ParameterizedTest
	@ValueSource(strings = { "nord", "al nord", "Al Sud", "nel centro Italia", "nell'Italia settentrionale",
			"Italia del nord", "nord-est", "centro-sud", "the north", "northern Italy", "in the south of Italy" })
	void aPartOfACountryIsBroad(String place) {
		assertThat(BroadArea.named(place)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "Torino", "Italia", "Sud Sudan", "Nordkapp", "North Berwick", "Centro Storico Roma",
			"Castelnuovo del Garda" })
	void aRealPlaceIsNot(String place) {
		assertThat(BroadArea.named(place)).isFalse();
	}

}
