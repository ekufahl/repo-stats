package de.kufahl.repostats.github;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Die Standardwerte aus {@code application.properties} kommen im Anwendungskontext an.
 */
@SpringBootTest
class GitHubPropertiesTests {

	@Autowired
	private GitHubProperties properties;

	@Test
	void defaultsFromApplicationProperties() {
		assertThat(this.properties.apiUrl()).isEqualTo(URI.create("https://api.github.com"));
		assertThat(this.properties.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
		assertThat(this.properties.readTimeout()).isEqualTo(Duration.ofSeconds(30));
	}

	@Test
	void toStringDoesNotContainToken() {
		assertThat(new GitHubProperties(URI.create("https://api.github.com"), "secret-token", Duration.ofSeconds(5),
				Duration.ofSeconds(30)))
			.hasToString("GitHubProperties[apiUrl=https://api.github.com, connectTimeout=PT5S, readTimeout=PT30S]");
	}

}
