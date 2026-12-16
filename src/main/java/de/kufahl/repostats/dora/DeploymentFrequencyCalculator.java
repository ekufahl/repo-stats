package de.kufahl.repostats.dora;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Collection;

/**
 * Berechnet die Deployment Frequency im halboffenen Zeitraum {@code [from, to)}.
 */
public final class DeploymentFrequencyCalculator {

	private DeploymentFrequencyCalculator() {
	}

	public static long countDeployments(Collection<Deployment> deployments, Instant from, Instant to) {
		return deployments.stream().filter(d -> !d.at().isBefore(from) && d.at().isBefore(to)).count();
	}

	/**
	 * {@code deployments / (days / 7)}, kaufmännisch auf zwei Nachkommastellen gerundet.
	 */
	public static double perWeek(long deployments, int days) {
		return BigDecimal.valueOf(deployments)
			.multiply(BigDecimal.valueOf(7))
			.divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP)
			.doubleValue();
	}

}
