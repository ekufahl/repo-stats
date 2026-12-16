package de.kufahl.repostats.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.web.client.RestClient;

/**
 * Testet den Client gegen einen lokalen HTTP-Server; die echte GitHub-API wird nie aufgerufen.
 */
class GitHubClientTests {

	private HttpServer server;

	private String baseUrl;

	private final List<HttpExchangeRecord> requests = new CopyOnWriteArrayList<>();

	private final Map<String, Response> responses = new ConcurrentHashMap<>();

	@BeforeEach
	void startServer() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.createContext("/", this::handle);
		this.server.start();
		this.baseUrl = "http://127.0.0.1:" + this.server.getAddress().getPort();
	}

	@AfterEach
	void stopServer() {
		this.server.stop(0);
	}

	@Test
	void readsAllPagesFollowingLinkHeader() {
		String page2 = this.baseUrl + "/repositories/1/releases?per_page=100&page=2";
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, """
				[{"tag_name":"v2","draft":false,"prerelease":false,"published_at":"2026-12-01T10:00:00Z","id":2}]
				""", "<" + page2 + ">; rel=\"next\", <" + page2 + ">; rel=\"last\""));
		this.responses.put("/repositories/1/releases?per_page=100&page=2", new Response(200, """
				[{"tag_name":"v1","draft":true,"prerelease":false,"published_at":null}]
				""", "<" + this.baseUrl + "/repositories/1/releases?per_page=100&page=1>; rel=\"prev\""));

		List<GitHubRelease> releases = new GitHubClient(RestClient.builder(), this.baseUrl, "").listReleases("owner", "repo");

		assertThat(releases).containsExactly(
				new GitHubRelease("v2", false, false, Instant.parse("2026-12-01T10:00:00Z")),
				new GitHubRelease("v1", true, false, null));
		assertThat(this.requests).hasSize(2);
	}

	@Test
	void unknownRepositoryThrowsNotFound() {
		this.responses.put("/repos/owner/missing/releases?per_page=100",
				new Response(404, "{\"message\":\"Not Found\"}", null));

		assertThatExceptionOfType(RepositoryNotFoundException.class)
			.isThrownBy(() -> new GitHubClient(RestClient.builder(), this.baseUrl, "").listReleases("owner", "missing"));
	}

	@Test
	void otherErrorsThrowApiExceptionWithoutToken() {
		this.responses.put("/repos/owner/repo/releases?per_page=100",
				new Response(403, "{\"message\":\"API rate limit exceeded\"}", null));

		assertThatExceptionOfType(GitHubApiException.class)
			.isThrownBy(() -> new GitHubClient(RestClient.builder(), this.baseUrl, "secret-token").listReleases("owner", "repo"))
			.satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("secret-token"));
	}

	@Test
	void doesNotFollowPaginationLinkToOtherHost() {
		int port = this.server.getAddress().getPort();
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]",
				"<http://localhost:" + port + "/repos/owner/repo/releases?page=2>; rel=\"next\""));

		assertThatExceptionOfType(GitHubApiException.class)
			.isThrownBy(() -> new GitHubClient(RestClient.builder(), this.baseUrl, "secret-token").listReleases("owner",
					"repo"));
		assertThat(this.requests).singleElement()
			.satisfies(r -> assertThat(r.uri()).isEqualTo("/repos/owner/repo/releases?per_page=100"));
	}

	@Test
	void sendsBearerTokenWhenConfigured() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null));

		new GitHubClient(RestClient.builder(), this.baseUrl, "secret-token").listReleases("owner", "repo");

		assertThat(this.requests).singleElement()
			.satisfies(r -> assertThat(r.authorization()).isEqualTo("Bearer secret-token"));
	}

	@Test
	void sendsNoAuthorizationWithoutToken() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null));

		new GitHubClient(RestClient.builder(), this.baseUrl, "").listReleases("owner", "repo");

		assertThat(this.requests).singleElement().satisfies(r -> assertThat(r.authorization()).isNull());
	}

	private void handle(HttpExchange exchange) throws IOException {
		String key = exchange.getRequestURI().toString();
		this.requests.add(new HttpExchangeRecord(key, exchange.getRequestHeaders().getFirst("Authorization")));
		Response response = this.responses.getOrDefault(key, new Response(500, "{}", null));
		byte[] body = response.body().getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		if (response.link() != null) {
			exchange.getResponseHeaders().add("Link", response.link());
		}
		exchange.sendResponseHeaders(response.status(), body.length);
		exchange.getResponseBody().write(body);
		exchange.close();
	}

	private record Response(int status, String body, String link) {
	}

	private record HttpExchangeRecord(String uri, String authorization) {
	}

}
