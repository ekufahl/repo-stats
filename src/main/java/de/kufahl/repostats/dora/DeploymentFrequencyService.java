package de.kufahl.repostats.dora;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import de.kufahl.repostats.github.GitHubClient;
import de.kufahl.repostats.github.GitHubRelease;

import org.springframework.stereotype.Service;

@Service
public class DeploymentFrequencyService {

	static final String SOURCE_RELEASES = "releases";

	private final GitHubClient gitHubClient;

	private final Clock clock;

	public DeploymentFrequencyService(GitHubClient gitHubClient, Clock clock) {
		this.gitHubClient = gitHubClient;
		this.clock = clock;
	}

	public DeploymentFrequency deploymentFrequency(String owner, String repo, int days) {
		Instant to = this.clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Instant from = to.minus(Duration.ofDays(days));
		List<Deployment> deployments = toDeployments(this.gitHubClient.listReleases(owner, repo));
		long count = DeploymentFrequencyCalculator.countDeployments(deployments, from, to);
		return new DeploymentFrequency(owner + "/" + repo, from, to, count,
				DeploymentFrequencyCalculator.perWeek(count, days), SOURCE_RELEASES);
	}

	static List<Deployment> toDeployments(List<GitHubRelease> releases) {
		return releases.stream()
			.filter(r -> !r.draft() && !r.prerelease() && r.publishedAt() != null)
			.map(r -> new Deployment(r.publishedAt()))
			.toList();
	}

}
