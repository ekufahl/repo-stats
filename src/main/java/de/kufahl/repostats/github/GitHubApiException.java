package de.kufahl.repostats.github;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Unerwartete Antwort der GitHub-API (z.B. Rate-Limit oder Serverfehler) oder ein Netzwerkfehler beim Zugriff
 * auf sie.
 */
@ResponseStatus(HttpStatus.BAD_GATEWAY)
public class GitHubApiException extends RuntimeException {

	public GitHubApiException(String message) {
		super(message);
	}

	public GitHubApiException(String message, Throwable cause) {
		super(message, cause);
	}

}
