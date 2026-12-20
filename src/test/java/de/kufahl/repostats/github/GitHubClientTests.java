package de.kufahl.repostats.github;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpConnectTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.assertj.core.api.Condition;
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

	/** Im Test erzeugte Clients, die nach dem Test geschlossen werden. */
	private final List<GitHubClient> clients = new CopyOnWriteArrayList<>();

	/** Hält langsame Antworten zurück, bis der Test vorbei ist. */
	private final CountDownLatch releaseSlowResponses = new CountDownLatch(1);

	@BeforeEach
	void startServer() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.createContext("/", this::handle);
		this.server.start();
		this.baseUrl = "http://127.0.0.1:" + this.server.getAddress().getPort();
	}

	@AfterEach
	void stopServer() {
		this.releaseSlowResponses.countDown();
		this.clients.forEach(GitHubClient::close);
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

		List<GitHubRelease> releases = client("").listReleases("owner", "repo");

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
			.isThrownBy(() -> client("").listReleases("owner", "missing"));
	}

	@Test
	void otherErrorsThrowApiExceptionWithoutToken() {
		this.responses.put("/repos/owner/repo/releases?per_page=100",
				new Response(403, "{\"message\":\"API rate limit exceeded\"}", null));

		assertThatExceptionOfType(GitHubApiException.class)
			.isThrownBy(() -> client("secret-token").listReleases("owner", "repo"))
			.satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("secret-token"));
	}

	@Test
	void doesNotFollowPaginationLinkToOtherHost() {
		int port = this.server.getAddress().getPort();
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]",
				"<http://localhost:" + port + "/repos/owner/repo/releases?page=2>; rel=\"next\""));

		assertThatExceptionOfType(GitHubApiException.class)
			.isThrownBy(() -> client("secret-token").listReleases("owner",
					"repo"));
		assertThat(this.requests).singleElement()
			.satisfies(r -> assertThat(r.uri()).isEqualTo("/repos/owner/repo/releases?per_page=100"));
	}

	@Test
	void sendsBearerTokenWhenConfigured() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null));

		client("secret-token").listReleases("owner", "repo");

		assertThat(this.requests).singleElement()
			.satisfies(r -> assertThat(r.authorization()).isEqualTo("Bearer secret-token"));
	}

	@Test
	void sendsNoAuthorizationWithoutToken() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null));

		client("").listReleases("owner", "repo");

		assertThat(this.requests).singleElement().satisfies(r -> assertThat(r.authorization()).isNull());
	}

	@Test
	void slowResponseThrowsTimeoutExceptionWithoutToken() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null, true));
		GitHubClient client = client("secret-token", Duration.ofMillis(200));

		long start = System.nanoTime();
		assertThatExceptionOfType(GitHubTimeoutException.class)
			.isThrownBy(() -> client.listReleases("owner", "repo"))
			.isNot(containingToken());
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
	}

	@Test
	void slowBodyThrowsTimeoutException() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null, false, true));

		long start = System.nanoTime();
		assertThatExceptionOfType(GitHubTimeoutException.class)
			.isThrownBy(() -> client("", Duration.ofMillis(200)).listReleases("owner", "repo"));
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
	}

	@Test
	void brokenBodyThrowsApiException() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[", null, false, false, true));

		assertThatExceptionOfType(GitHubApiException.class)
			.isThrownBy(() -> client("", Duration.ofSeconds(5)).listReleases("owner", "repo"));
	}

	@Test
	void readTimeoutAppliesPerPage() {
		String page2 = this.baseUrl + "/repos/owner/repo/releases?per_page=100&page=2";
		this.responses.put("/repos/owner/repo/releases?per_page=100",
				new Response(200, "[]", "<" + page2 + ">; rel=\"next\""));
		this.responses.put("/repos/owner/repo/releases?per_page=100&page=2", new Response(200, "[]", null, true));

		assertThatExceptionOfType(GitHubTimeoutException.class)
			.isThrownBy(() -> client("", Duration.ofMillis(200)).listReleases("owner", "repo"));
		assertThat(this.requests).hasSize(2);
	}

	@Test
	void connectionRefusedThrowsApiException() throws IOException {
		int freePort;
		try (ServerSocket socket = new ServerSocket(0)) {
			freePort = socket.getLocalPort();
		}
		GitHubClient client = register(new GitHubClient(RestClient.builder(), new GitHubProperties(
				URI.create("http://127.0.0.1:" + freePort), "secret-token", Duration.ofSeconds(1), Duration.ofSeconds(1))));

		assertThatExceptionOfType(GitHubApiException.class).isThrownBy(() -> client.listReleases("owner", "repo"))
			.isNot(containingToken());
	}

	@Test
	void closedClientSendsNoRequests() {
		this.responses.put("/repos/owner/repo/releases?per_page=100", new Response(200, "[]", null));
		GitHubClient client = client("");

		client.close();

		assertThatExceptionOfType(GitHubApiException.class).isThrownBy(() -> client.listReleases("owner", "repo"));
		assertThat(this.requests).isEmpty();
	}

	@Test
	void distinguishesTimeoutsByCause() {
		assertThat(GitHubClient.isTimeout(new RuntimeException(new HttpConnectTimeoutException("x"))))
			.isTrue();
		assertThat(GitHubClient.isTimeout(new RuntimeException(new SocketTimeoutException("x")))).isTrue();
		assertThat(GitHubClient.isTimeout(new RuntimeException("timed out", new ConnectException()))).isFalse();
	}

	private GitHubClient client(String token) {
		return client(token, Duration.ofSeconds(30));
	}

	private GitHubClient client(String token, Duration readTimeout) {
		return register(new GitHubClient(RestClient.builder(),
				new GitHubProperties(URI.create(this.baseUrl), token, Duration.ofSeconds(5), readTimeout)));
	}

	private GitHubClient register(GitHubClient client) {
		this.clients.add(client);
		return client;
	}

	private static Condition<Throwable> containingToken() {
		return new Condition<>(ex -> {
			for (Throwable t = ex; t != null; t = t.getCause()) {
				if (String.valueOf(t.getMessage()).contains("secret-token")) {
					return true;
				}
			}
			return false;
		}, "message containing the token");
	}

	private void handle(HttpExchange exchange) throws IOException {
		String key = exchange.getRequestURI().toString();
		this.requests.add(new HttpExchangeRecord(key, exchange.getRequestHeaders().getFirst("Authorization")));
		Response response = this.responses.getOrDefault(key, new Response(500, "{}", null));
		if (response.slow()) {
			awaitRelease();
		}
		byte[] body = response.body().getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		if (response.link() != null) {
			exchange.getResponseHeaders().add("Link", response.link());
		}
		if (response.truncated()) {
			// Längere Länge ankündigen als gesendet wird, dann Verbindung schließen.
			exchange.sendResponseHeaders(response.status(), body.length + 100);
			exchange.getResponseBody().write(body);
			exchange.close();
			return;
		}
		exchange.sendResponseHeaders(response.status(), body.length);
		if (response.slowBody()) {
			exchange.getResponseBody().flush();
			awaitRelease();
		}
		exchange.getResponseBody().write(body);
		exchange.close();
	}

	private void awaitRelease() {
		try {
			this.releaseSlowResponses.await(5, TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * @param slow Antwort erst nach Testende senden
	 * @param slowBody Header sofort senden, Body erst nach Testende
	 * @param truncated Verbindung mitten im Body schließen
	 */
	private record Response(int status, String body, String link, boolean slow, boolean slowBody,
			boolean truncated) {

		Response(int status, String body, String link) {
			this(status, body, link, false, false, false);
		}

		Response(int status, String body, String link, boolean slow) {
			this(status, body, link, slow, false, false);
		}

		Response(int status, String body, String link, boolean slow, boolean slowBody) {
			this(status, body, link, slow, slowBody, false);
		}

	}

	private record HttpExchangeRecord(String uri, String authorization) {
	}

}
