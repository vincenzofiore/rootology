package app.rootology.ui;

import app.rootology.decision.Note;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.SvgIcon;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Notes and decision reasons in the person's language (#31). */
class NoteAndReasonTextTest {

	private final Translations translations = new Translations();

	private final NoteText.Texts italian = (key, args) -> translations.getTranslation(key, Locale.ITALIAN, args);

	private final NoteText.Texts english = (key, args) -> translations.getTranslation(key, Locale.ENGLISH, args);

	@Test
	void notesAreWordedWithTheirValuesAndDatesInTheLanguage() {
		Note minimum = Note.of(Note.Kind.FORECAST_MINIMUM, "-2.0", "2026-11-06", "");
		Note stale = Note.of(Note.Kind.NO_SMITH_PERIOD, "2026-11-04T07:30");
		Note excluded = Note.of(Note.Kind.FROST_EXCLUDED, "frost-risk-v1", "Pisello");

		assertThat(NoteText.text(minimum, italian, Locale.ITALIAN))
			.isEqualTo("Minima prevista nei prossimi 7 giorni: -2.0 °C, venerdì 6 novembre (MET Norway).");
		assertThat(NoteText.text(minimum, english, Locale.ENGLISH)).contains("Friday 6 November");
		assertThat(NoteText.text(stale, italian, Locale.ITALIAN))
			.endsWith("Previsione del 4 novembre 07:30: il servizio non risponde.");
		assertThat(NoteText.text(excluded, italian, Locale.ITALIAN))
			.isEqualTo("Sconsigliate adesso per rischio gelo: Pisello (regola frost-risk-v1).");
		assertThat(NoteText.tone(excluded)).isEqualTo(NoteText.Tone.RISK);
		assertThat(minimum.english())
			.isEqualTo("Forecast minimum in the next 7 days: -2.0 °C on Fri 6 Nov (MET Norway).");
	}

	@Test
	void aPartOfACountryIsToldUnderTheAnswerAndTheOldZoneNotesStayReadable() {
		Note broad = Note.of(Note.Kind.BROAD_PLACE, "al nord", "Orto Roma");
		Note old = Note.of(Note.Kind.ZONE_OF_QUESTION, "NORD", "CENTRO");

		assertThat(NoteText.text(broad, italian, Locale.ITALIAN)).isEqualTo("«al nord» è troppo ampio per un "
				+ "calendario: ho risposto per Orto Roma. Per un altro posto, scrivi il nome della città.");
		assertThat(NoteText.actionable(broad)).as("not hidden under \"Why this answer?\"").isTrue();
		assertThat(NoteText.text(old, italian, Locale.ITALIAN)).contains("NORD", "CENTRO");
	}

	@Test
	void frostAndBlightNotesUseOurOwnDrawingsTheOthersStayOnVaadinIcons() {
		Component frost = NoteText.icon(Note.of(Note.Kind.FROST_EXCLUDED, "frost-risk-v1", "Pisello"));
		Component blight = NoteText.icon(Note.of(Note.Kind.SMITH_PERIOD, "2026-11-06", "Pomodoro", "rule", ""));
		Component other = NoteText.icon(Note.of(Note.Kind.PLOT_NOT_FOUND, "Nord", "Terrazzo"));

		assertThat(frost).isInstanceOf(SvgIcon.class);
		assertThat(((SvgIcon) frost).getSrc()).isEqualTo("icons/seasons/winter.svg");
		assertThat(blight).isInstanceOf(SvgIcon.class);
		assertThat(((SvgIcon) blight).getSrc()).isEqualTo("icons/alerts/blight.svg");
		assertThat(other).isInstanceOf(Icon.class);
	}

	@Test
	void theNamesOfAGardenOrPlotNotFoundAreFilledIn() {
		Note plot = Note.of(Note.Kind.PLOT_NOT_FOUND, "Nord", "Terrazzo");
		Note garden = Note.of(Note.Kind.GARDEN_OF_QUESTION, "Orto sul tetto", "Terrazzo");

		assertThat(NoteText.text(plot, italian, Locale.ITALIAN))
			.startsWith("Nell’orto Terrazzo non c’è un’area che si chiami “Nord”");
		assertThat(NoteText.text(garden, english, Locale.ENGLISH)).doesNotContain("{0}", "{1}")
			.contains("Orto sul tetto", "Terrazzo");
	}

	@Test
	void onlyRisksAndWhatThePersonCanFixStayInSightTheRestIsFolded() {
		assertThat(NoteText.actionable(Note.of(Note.Kind.FROST_EXCLUDED, "frost-risk-v1", "Lattuga"))).isTrue();
		assertThat(NoteText.actionable(Note.of(Note.Kind.NO_COORDINATES_FROST))).isTrue();
		assertThat(NoteText.actionable(Note.of(Note.Kind.FORECAST_MINIMUM, "1.0", "2026-11-06", ""))).isFalse();
		assertThat(NoteText.actionable(Note.of(Note.Kind.FROST_UNKNOWN, "Pomodoro"))).isFalse();
		assertThat(NoteText.actionable(Note.of(Note.Kind.ALTITUDE_COAST))).isFalse();
	}

	@Test
	void theConfidenceIsSaidInThreeWords() {
		assertThat(AnswerCard.confidenceKey(0.92)).isEqualTo("card.confidence.high");
		assertThat(AnswerCard.confidenceKey(0.80)).isEqualTo("card.confidence.high");
		assertThat(AnswerCard.confidenceKey(0.70)).isEqualTo("card.confidence.good");
		assertThat(AnswerCard.confidenceKey(0.55)).isEqualTo("card.confidence.fair");
	}

	@Test
	void everyNoteKindHasATextInBothLanguages() {
		for (Note.Kind kind : Note.Kind.values()) {
			Note note = switch (kind) {
				case FORECAST_MINIMUM -> Note.of(kind, "1.0", "2026-11-06", "");
				case SMITH_PERIOD -> Note.of(kind, "2026-11-06", "Pomodoro", "smith-period-v1", "");
				case NO_SMITH_PERIOD -> Note.of(kind, "");
				default -> Note.of(kind, "frost-risk-v1", "Pisello");
			};
			assertThat(NoteText.text(note, italian, Locale.ITALIAN)).as(kind.name()).doesNotStartWith("!");
			assertThat(NoteText.text(note, english, Locale.ENGLISH)).as(kind.name()).doesNotStartWith("!");
		}
	}

	@Test
	void knownReasonsAreTranslatedAndOthersKept() {
		assertThat(ReasonText.text("lavanda is not in the dataset", italian))
			.isEqualTo("lavanda non è tra le colture e i parassiti che Rootology conosce");
		assertThat(ReasonText.text("Jev: low confidence (0,42)", italian))
			.isEqualTo("i fatti trovati non bastano per una risposta sicura");
		assertThat(ReasonText.text("Jev: the facts do not answer this (p=0.18)", english))
			.isEqualTo("the facts found are not enough to answer");
		assertThat(ReasonText.text("From experience", italian)).isEqualTo("From experience");
	}

	@Test
	void aDecisionLayersNumberIsKeptApartFromItsWords() {
		// #114: a gardener reads words; the number stays for whoever wants it, as the
		// words' tooltip.
		assertThat(ReasonText.worded("Jev: the facts do not answer this (p=0,08)", italian))
			.isEqualTo(new ReasonText.Worded("i fatti trovati non bastano a rispondere", "probabilità 0,08"));
		assertThat(ReasonText.worded("Jev: confident (0.91)", english).number()).isEqualTo("confidence 0.91");
		assertThat(ReasonText.worded("lavanda is not in the dataset", italian).number()).isNull();
		assertThat(ReasonText.worded("From experience", italian))
			.isEqualTo(new ReasonText.Worded("From experience", null));
	}

}
