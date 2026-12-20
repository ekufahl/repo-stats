package de.kufahl.repostats.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * Die Standardwerte aus {@code application.properties} kommen im Anwendungskontext an; Umgebungsvariablen werden
 * nachgebildet, nicht gesetzt.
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
	void gitHubActionsApiUrlIsIgnored() throws IOException {
		GitHubProperties bound = bind(Map.of("GITHUB_API_URL", "https://ghe.example.invalid/api/v3",
				"GITHUB_CONNECTTIMEOUT", "1s", "GITHUB_READTIMEOUT", "1s"));

		assertThat(bound.apiUrl()).isEqualTo(URI.create("https://api.github.com"));
		assertThat(bound.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
		assertThat(bound.readTimeout()).isEqualTo(Duration.ofSeconds(30));
	}

	@Test
	void ownEnvironmentVariablesOverrideDefaults() throws IOException {
		GitHubProperties bound = bind(Map.of("REPOSTATS_GITHUB_APIURL", "https://ghe.example.invalid/api/v3",
				"REPOSTATS_GITHUB_CONNECTTIMEOUT", "2s", "REPOSTATS_GITHUB_READTIMEOUT", "10s"));

		assertThat(bound.apiUrl()).isEqualTo(URI.create("https://ghe.example.invalid/api/v3"));
		assertThat(bound.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
		assertThat(bound.readTimeout()).isEqualTo(Duration.ofSeconds(10));
	}

	@Test
	void tokenFromGitHubToken() throws IOException {
		assertThat(bind(Map.of("GITHUB_TOKEN", "github-token")).token()).isEqualTo("github-token");
	}

	@Test
	void ownTokenVariableWinsOverGitHubToken() throws IOException {
		assertThat(bind(Map.of("GITHUB_TOKEN", "github-token", "REPOSTATS_GITHUB_TOKEN", "own-token")).token())
			.isEqualTo("own-token");
	}

	@Test
	void tokenIsEmptyWithoutVariables() throws IOException {
		assertThat(bind(Map.of()).token()).isEmpty();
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
			.withMessageContaining("repo-stats.github.connect-timeout");
		assertThatIllegalArgumentException().isThrownBy(() -> new GitHubProperties(apiUrl, "", valid, invalid))
			.withMessageContaining("repo-stats.github.read-timeout");
	}

	/**
	 * Bindet wie die Anwendung: nachgebildete Umgebungsvariablen vor {@code application.properties}, Platzhalter wie
	 * {@code ${GITHUB_TOKEN:}} werden aufgelöst.
	 */
	private static GitHubProperties bind(Map<String, Object> environmentVariables) throws IOException {
		StandardEnvironment environment = new StandardEnvironment();
		MutablePropertySources sources = environment.getPropertySources();
		sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
		sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
		sources.addFirst(new SystemEnvironmentPropertySource(
				StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, environmentVariables));
		new PropertiesPropertySourceLoader().load("application.properties", new ClassPathResource("application.properties"))
			.forEach(sources::addLast);
		ConfigurationPropertySources.attach(environment);
		return Binder.get(environment).bind("repo-stats.github", GitHubProperties.class).get();
	}

}
