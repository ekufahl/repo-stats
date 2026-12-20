package de.kufahl.repostats.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

	@ParameterizedTest
	@ValueSource(strings = { "PT0S", "PT-1S" })
	void rejectsNonPositiveTimeouts(String value) {
		URI apiUrl = URI.create("https://api.github.com");
		Duration invalid = Duration.parse(value);
		Duration valid = Duration.ofSeconds(5);

		assertThatIllegalArgumentException().isThrownBy(() -> new GitHubProperties(apiUrl, "", invalid, valid))
			.withMessageContaining("github.connect-timeout");
		assertThatIllegalArgumentException().isThrownBy(() -> new GitHubProperties(apiUrl, "", valid, invalid))
			.withMessageContaining("github.read-timeout");
	}

}
