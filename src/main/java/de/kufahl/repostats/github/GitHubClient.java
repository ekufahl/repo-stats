package de.kufahl.repostats.github;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Zugriff auf die GitHub-REST-API.
 */
@Component
public class GitHubClient implements AutoCloseable {

	static final int PAGE_SIZE = 100;

	private static final Pattern NEXT_LINK = Pattern.compile("<([^>]+)>;\\s*rel=\"next\"");

	private static final ParameterizedTypeReference<List<GitHubRelease>> RELEASES = new ParameterizedTypeReference<>() {
	};

	private final HttpClient httpClient;

	private final RestClient restClient;

	private final URI apiUrl;

	private final Duration readTimeout;

	public GitHubClient(RestClient.Builder restClientBuilder, GitHubProperties properties) {
		this.apiUrl = properties.apiUrl();
		this.readTimeout = properties.readTimeout();
		this.httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
		// Eigene Request-Factory nur für diesen Client, damit die Timeouts nicht global gelten.
		RestClient.Builder builder = restClientBuilder.clone()
			.requestFactory(requestFactory(this.httpClient, properties.readTimeout()))
			.defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
			.defaultHeader("X-GitHub-Api-Version", "2022-11-28")
			.defaultStatusHandler(status -> status.isError(), (request, response) -> {
				// Keine Request-Header in die Meldung aufnehmen, damit das Token nie geloggt wird.
				throw new GitHubApiException("GitHub API responded with " + response.getStatusCode().value());
			});
		if (StringUtils.hasText(properties.token())) {
			builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.token());
		}
		this.restClient = builder.build();
	}

	private static JdkClientHttpRequestFactory requestFactory(HttpClient httpClient, Duration readTimeout) {
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		// Gilt je HTTP-Anfrage, also je Seite bei der Paginierung.
		requestFactory.setReadTimeout(readTimeout);
		return requestFactory;
	}

	/**
	 * Schließt den zugrunde liegenden {@link HttpClient} samt Verbindungen und Threads. Spring ruft das beim
	 * Herunterfahren des Anwendungskontexts auf.
	 */
	@Override
	public void close() {
		this.httpClient.close();
	}

	/**
	 * Liest alle Releases eines Repositories, Seite für Seite über den {@code Link}-Header.
	 * @throws RepositoryNotFoundException wenn GitHub 404 liefert
	 */
	public List<GitHubRelease> listReleases(String owner, String repo) {
		URI next = UriComponentsBuilder.fromUri(this.apiUrl)
			.path("/repos/{owner}/{repo}/releases")
			.queryParam("per_page", PAGE_SIZE)
			.buildAndExpand(owner, repo)
			.encode()
			.toUri();
		List<GitHubRelease> releases = new ArrayList<>();
		while (next != null) {
			ResponseEntity<List<GitHubRelease>> response = fetch(next, owner + "/" + repo);
			if (response.getBody() != null) {
				releases.addAll(response.getBody());
			}
			next = nextPage(response.getHeaders().getFirst(HttpHeaders.LINK));
			if (next != null && !isSameOrigin(next)) {
				// Das Token darf nur an die konfigurierte GitHub-API gehen.
				throw new GitHubApiException("GitHub API returned a pagination link to a different host");
			}
		}
		return releases;
	}

	private ResponseEntity<List<GitHubRelease>> fetch(URI uri, String repository) {
		long start = System.nanoTime();
		try {
			return this.restClient.get()
				.uri(uri)
				.accept(MediaType.APPLICATION_JSON)
				.retrieve()
				.onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(), (request, response) -> {
					throw new RepositoryNotFoundException(repository);
				})
				.toEntity(RELEASES);
		}
		catch (ResourceAccessException ex) {
			// Meldungen ohne Request-Header, damit das Token nie geloggt wird.
			if (isTimeout(ex)) {
				throw new GitHubTimeoutException("GitHub API did not respond in time", ex);
			}
			throw new GitHubApiException("GitHub API is not reachable", ex);
		}
		catch (RestClientException ex) {
			if (!hasCause(ex, IOException.class)) {
				throw ex;
			}
			// Läuft der Read-Timeout beim Lesen des Bodys ab, schließt Spring nur den Stream; die Ursache ist dann
			// eine allgemeine IOException. Ein Timeout liegt vor, wenn die Anfrage den Read-Timeout erreicht hat.
			if (Duration.ofNanos(System.nanoTime() - start).compareTo(this.readTimeout) >= 0) {
				throw new GitHubTimeoutException("GitHub API did not respond in time", ex);
			}
			throw new GitHubApiException("GitHub API response could not be read", ex);
		}
	}

	/**
	 * Unterscheidet Timeouts an der Ursache, nicht an der Fehlermeldung.
	 * {@link java.net.http.HttpConnectTimeoutException} ist eine {@link HttpTimeoutException}.
	 */
	static boolean isTimeout(Throwable ex) {
		return hasCause(ex, HttpTimeoutException.class) || hasCause(ex, SocketTimeoutException.class);
	}

	private static boolean hasCause(Throwable ex, Class<? extends Throwable> type) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (type.isInstance(cause)) {
				return true;
			}
		}
		return false;
	}

	private boolean isSameOrigin(URI uri) {
		return this.apiUrl.getScheme().equalsIgnoreCase(uri.getScheme())
				&& this.apiUrl.getHost().equalsIgnoreCase(uri.getHost()) && port(this.apiUrl) == port(uri);
	}

	private static int port(URI uri) {
		if (uri.getPort() != -1) {
			return uri.getPort();
		}
		return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
	}

	static URI nextPage(String linkHeader) {
		if (linkHeader == null) {
			return null;
		}
		Matcher matcher = NEXT_LINK.matcher(linkHeader);
		return matcher.find() ? URI.create(matcher.group(1)) : null;
	}

}
