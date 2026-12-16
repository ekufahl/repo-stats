package de.kufahl.repostats.dora;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

class DeploymentFrequencyCalculatorTests {

	private static final Instant FROM = Instant.parse("2026-09-17T00:00:00Z");

	private static final Instant TO = Instant.parse("2026-12-16T00:00:00Z");

	@Test
	void countsDeploymentExactlyOnFrom() {
		assertThat(DeploymentFrequencyCalculator.countDeployments(List.of(new Deployment(FROM)), FROM, TO)).isEqualTo(1);
	}

	@Test
	void excludesDeploymentExactlyOnTo() {
		assertThat(DeploymentFrequencyCalculator.countDeployments(List.of(new Deployment(TO)), FROM, TO)).isZero();
	}

	@Test
	void excludesDeploymentsOutsideRange() {
		List<Deployment> deployments = List.of(new Deployment(FROM.minusSeconds(1)), new Deployment(FROM.plusSeconds(1)),
				new Deployment(TO.minusSeconds(1)), new Deployment(TO.plusSeconds(1)));
		assertThat(DeploymentFrequencyCalculator.countDeployments(deployments, FROM, TO)).isEqualTo(2);
	}

	@Test
	void emptyRangeHasNoDeployments() {
		assertThat(DeploymentFrequencyCalculator.countDeployments(List.of(), FROM, TO)).isZero();
		assertThat(DeploymentFrequencyCalculator.perWeek(0, 90)).isZero();
	}

	@Test
	void perWeekIsRoundedToTwoDecimals() {
		assertThat(DeploymentFrequencyCalculator.perWeek(12, 90)).isEqualTo(0.93);
		assertThat(DeploymentFrequencyCalculator.perWeek(1, 3)).isEqualTo(2.33);
		assertThat(DeploymentFrequencyCalculator.perWeek(2, 3)).isEqualTo(4.67);
		assertThat(DeploymentFrequencyCalculator.perWeek(7, 7)).isEqualTo(7.0);
	}

}
