package de.kufahl.repostats.github;

import java.net.URI;
import java.time.Duration;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Einstellungen für den {@link GitHubClient} ({@code repo-stats.github.*}). Die Standardwerte stehen in
 * {@code application.properties}.
 *
 * @param apiUrl Basis-URL der GitHub-API
 * @param token optionales Token; leer bedeutet anonyme Anfragen
 * @param connectTimeout maximale Zeit für den Verbindungsaufbau
 * @param readTimeout maximale Zeit für eine einzelne HTTP-Anfrage (je Seite bei der Paginierung)
 */
@Validated
@ConfigurationProperties("repo-stats.github")
public record GitHubProperties(@NotNull URI apiUrl, String token, @NotNull Duration connectTimeout,
		@NotNull Duration readTimeout) {

	public GitHubProperties {
		requirePositive("repo-stats.github.connect-timeout", connectTimeout);
		requirePositive("repo-stats.github.read-timeout", readTimeout);
	}

	private static void requirePositive(String name, Duration value) {
		if (value != null && !value.isPositive()) {
			throw new IllegalArgumentException(name + " must be positive, but was " + value);
		}
	}

	@Override
	public String toString() {
		// Das Token nie ausgeben, auch nicht versehentlich über toString().
		return "GitHubProperties[apiUrl=" + this.apiUrl + ", connectTimeout=" + this.connectTimeout + ", readTimeout="
				+ this.readTimeout + "]";
	}

}
