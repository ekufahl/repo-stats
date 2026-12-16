package de.kufahl.repostats.github;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Ausschnitt eines Releases aus der GitHub-API.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubRelease(
		@JsonProperty("tag_name") String tagName,
		@JsonProperty("draft") boolean draft,
		@JsonProperty("prerelease") boolean prerelease,
		@JsonProperty("published_at") Instant publishedAt) {
}
