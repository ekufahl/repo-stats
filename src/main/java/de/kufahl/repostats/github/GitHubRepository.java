package de.kufahl.repostats.github;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ein GitHub-Repository, z.B. erkannt aus einer vom Benutzer eingegebenen URL.
 *
 * @param owner Besitzer (Benutzer oder Organisation)
 * @param name Name des Repositories
 */
public record GitHubRepository(String owner, String name) {

	/**
	 * Optionaler Präfix {@code http(s)://}, {@code www.}, {@code github.com/} (Host ohne Beachtung von
	 * Groß-/Kleinschreibung), dann {@code owner/repo}, danach optional weitere Pfadteile, Query oder Fragment.
	 */
	private static final Pattern INPUT = Pattern
		.compile("(?:(?i:(?:https?://)?(?:www\\.)?github\\.com)/)?([^/?#]+)/([^/?#]+)(?:[/?#].*)?");

	private static final Pattern OWNER = Pattern.compile("[A-Za-z0-9-]{1,39}");

	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1,100}");

	private static final String GIT_SUFFIX = ".git";

	/**
	 * Erkennt ein Repository aus {@code https://github.com/owner/repo}, {@code github.com/owner/repo} oder
	 * {@code owner/repo}.
	 * @return das Repository oder leer, wenn die Eingabe kein GitHub-Repository bezeichnet
	 */
	public static Optional<GitHubRepository> parse(String input) {
		if (input == null) {
			return Optional.empty();
		}
		Matcher matcher = INPUT.matcher(input.strip());
		if (!matcher.matches()) {
			return Optional.empty();
		}
		String owner = matcher.group(1);
		String name = matcher.group(2);
		if (name.endsWith(GIT_SUFFIX)) {
			name = name.substring(0, name.length() - GIT_SUFFIX.length());
		}
		// "." und ".." würden beim Aufruf der API den Pfad verändern; GitHub erlaubt sie als Namen ohnehin nicht.
		if (!OWNER.matcher(owner).matches() || !NAME.matcher(name).matches() || name.equals(".")
				|| name.equals("..")) {
			return Optional.empty();
		}
		return Optional.of(new GitHubRepository(owner, name));
	}

	/**
	 * @return {@code owner/repo}
	 */
	public String fullName() {
		return this.owner + "/" + this.name;
	}

	/**
	 * @return die Seite des Repositories auf github.com
	 */
	public String htmlUrl() {
		return "https://github.com/" + fullName();
	}

}
