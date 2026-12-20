package de.kufahl.repostats.github;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Die GitHub-API hat nicht innerhalb des Connect- oder Read-Timeouts geantwortet.
 */
@ResponseStatus(HttpStatus.GATEWAY_TIMEOUT)
public class GitHubTimeoutException extends RuntimeException {

	public GitHubTimeoutException(String message, Throwable cause) {
		super(message, cause);
	}

}
