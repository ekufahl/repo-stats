package de.kufahl.repostats.github;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class GitHubRepositoryTests {

	private static final GitHubRepository EXPECTED = new GitHubRepository("owner", "repo");

	@Test
	void httpsUrl() {
		assertThat(GitHubRepository.parse("https://github.com/owner/repo")).contains(EXPECTED);
	}

	@Test
	void httpUrl() {
		assertThat(GitHubRepository.parse("http://github.com/owner/repo")).contains(EXPECTED);
	}

	@Test
	void httpsUrlWithWww() {
		assertThat(GitHubRepository.parse("https://www.github.com/owner/repo")).contains(EXPECTED);
	}

	@Test
	void httpUrlWithWww() {
		assertThat(GitHubRepository.parse("http://www.github.com/owner/repo")).contains(EXPECTED);
	}

	@Test
	void hostWithoutScheme() {
		assertThat(GitHubRepository.parse("github.com/owner/repo")).contains(EXPECTED);
	}

	@Test
	void hostWithWwwWithoutScheme() {
		assertThat(GitHubRepository.parse("www.github.com/owner/repo")).contains(EXPECTED);
	}

	@Test
	void ownerAndRepoOnly() {
		assertThat(GitHubRepository.parse("owner/repo")).contains(EXPECTED);
	}

	@Test
	void hostIsCaseInsensitive() {
		assertThat(GitHubRepository.parse("HTTPS://WWW.GitHub.COM/owner/repo")).contains(EXPECTED);
	}

	@Test
	void keepsCaseOfOwnerAndRepo() {
		assertThat(GitHubRepository.parse("https://github.com/Spring-Projects/Spring-Boot"))
			.contains(new GitHubRepository("Spring-Projects", "Spring-Boot"));
	}

	@Test
	void ignoresSurroundingWhitespace() {
		assertThat(GitHubRepository.parse("  \thttps://github.com/owner/repo \n")).contains(EXPECTED);
	}

	@Test
	void ignoresTrailingSlash() {
		assertThat(GitHubRepository.parse("https://github.com/owner/repo/")).contains(EXPECTED);
	}

	@Test
	void ignoresGitSuffix() {
		assertThat(GitHubRepository.parse("https://github.com/owner/repo.git")).contains(EXPECTED);
	}

	@Test
	void ignoresFurtherPathQueryAndFragment() {
		assertThat(GitHubRepository.parse("https://github.com/owner/repo/tree/main?tab=readme#usage"))
			.contains(EXPECTED);
	}

	@Test
	void ignoresQueryDirectlyAfterRepo() {
		assertThat(GitHubRepository.parse("https://github.com/owner/repo?tab=readme")).contains(EXPECTED);
	}

	@Test
	void ignoresFragmentDirectlyAfterRepo() {
		assertThat(GitHubRepository.parse("https://github.com/owner/repo#readme")).contains(EXPECTED);
	}

	@Test
	void acceptsAllowedCharactersAtMaximumLength() {
		String owner = "a-1".repeat(13);
		String name = "r._-".repeat(25);
		assertThat(GitHubRepository.parse(owner + "/" + name)).contains(new GitHubRepository(owner, name));
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = {
			// leer
			"", "   ",
			// anderer Host
			"https://gitlab.com/owner/repo", "https://github.example.com/owner/repo", "https://api.github.com/owner/repo",
			"example.com/owner/repo", "https://github.com.evil.com/owner/repo",
			// fehlendes repo
			"owner", "owner/", "https://github.com/owner", "https://github.com/owner/", "github.com/owner",
			"https://github.com/", "/repo",
			// ungültige Zeichen
			"own_er/repo", "own.er/repo", "owner/re po", "owner/re$po", "owner/<script>alert(1)</script>",
			"https://github.com/ow ner/repo",
			// zu lang
			"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa/repo",
			// nur Suffix bzw. Pfad-Navigation
			"owner/.git", "owner/.", "owner/..",
			// anderes Schema
			"ftp://github.com/owner/repo", "git@github.com:owner/repo.git" })
	void rejectsInvalidInput(String input) {
		assertThat(GitHubRepository.parse(input)).isEmpty();
	}

	@Test
	void repoNameLongerThan100IsRejected() {
		assertThat(GitHubRepository.parse("owner/" + "r".repeat(101))).isEmpty();
	}

	@Test
	void fullNameAndHtmlUrl() {
		assertThat(EXPECTED.fullName()).isEqualTo("owner/repo");
		assertThat(EXPECTED.htmlUrl()).isEqualTo("https://github.com/owner/repo");
	}

}
