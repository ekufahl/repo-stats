package de.kufahl.repostats.github;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class RepositoryNotFoundException extends RuntimeException {

	public RepositoryNotFoundException(String repository) {
		super("Repository not found: " + repository);
	}

}
