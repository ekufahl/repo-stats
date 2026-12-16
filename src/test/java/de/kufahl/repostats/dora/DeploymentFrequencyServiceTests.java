package de.kufahl.repostats.dora;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import de.kufahl.repostats.github.GitHubClient;
import de.kufahl.repostats.github.GitHubRelease;

import org.junit.jupiter.api.Test;

class DeploymentFrequencyServiceTests {

	private static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

	private static final Instant FROM = Instant.parse("2026-09-17T00:00:00Z");

	private final GitHubClient client = mock(GitHubClient.class);

	private final DeploymentFrequencyService service = new DeploymentFrequencyService(this.client,
			Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void countsOnlyPublishedFinalReleasesInRange() {
		given(this.client.listReleases("owner", "repo")).willReturn(List.of(
				release(FROM, false, false), // genau auf from: zählt
				release(NOW, false, false), // genau auf to: zählt nicht
				release(NOW.minusSeconds(60), true, false), // Entwurf
				release(NOW.minusSeconds(60), false, true), // Vorabversion
				release(null, true, false), // unveröffentlichter Entwurf
				release(FROM.minusSeconds(1), false, false), // vor dem Zeitraum
				release(NOW.minusSeconds(60), false, false)));

		DeploymentFrequency result = this.service.deploymentFrequency("owner", "repo", 90);

		assertThat(result).isEqualTo(new DeploymentFrequency("owner/repo", FROM, NOW, 2, 0.16, "releases"));
	}

	@Test
	void emptyRange() {
		given(this.client.listReleases("owner", "repo")).willReturn(List.of());

		DeploymentFrequency result = this.service.deploymentFrequency("owner", "repo", 7);

		assertThat(result.from()).isEqualTo(Instant.parse("2026-12-09T00:00:00Z"));
		assertThat(result.deployments()).isZero();
		assertThat(result.deploymentsPerWeek()).isZero();
	}

	private static GitHubRelease release(Instant publishedAt, boolean draft, boolean prerelease) {
		return new GitHubRelease("v", draft, prerelease, publishedAt);
	}

}
