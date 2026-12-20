package de.kufahl.repostats.overview;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import de.kufahl.repostats.dora.DeploymentFrequency;

/**
 * Deployment Frequency für die Anzeige, fertig im deutschen Format.
 */
record DeploymentFrequencyView(String from, String to, String deployments, String deploymentsPerWeek,
		String source) {

	/** Feste Locale, unabhängig von der Sprache des Browsers. */
	static final Locale LOCALE = Locale.GERMANY;

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", LOCALE)
		.withZone(ZoneOffset.UTC);

	static DeploymentFrequencyView of(DeploymentFrequency frequency) {
		return new DeploymentFrequencyView(formatDate(frequency.from()), formatDate(frequency.to()),
				number("#,##0").format(frequency.deployments()),
				number("#,##0.##").format(frequency.deploymentsPerWeek()), source(frequency.source()));
	}

	private static String formatDate(Instant instant) {
		return DATE.format(instant);
	}

	// DecimalFormat ist nicht threadsicher, deshalb je Aufruf neu.
	private static DecimalFormat number(String pattern) {
		return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(LOCALE));
	}

	private static String source(String source) {
		return "releases".equals(source) ? "GitHub-Releases" : source;
	}

}
