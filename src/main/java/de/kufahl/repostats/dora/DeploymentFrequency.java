package de.kufahl.repostats.dora;

import java.time.Instant;

public record DeploymentFrequency(String repository, Instant from, Instant to, long deployments,
		double deploymentsPerWeek, String source) {
}
