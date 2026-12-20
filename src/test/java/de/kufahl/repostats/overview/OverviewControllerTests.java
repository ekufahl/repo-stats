package de.kufahl.repostats.overview;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Locale;

import de.kufahl.repostats.dora.DeploymentFrequency;
import de.kufahl.repostats.dora.DeploymentFrequencyService;
import de.kufahl.repostats.github.GitHubApiException;
import de.kufahl.repostats.github.RepositoryNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OverviewController.class)
class OverviewControllerTests {

	private static final DeploymentFrequency RESULT = new DeploymentFrequency("spring-projects/spring-boot",
			Instant.parse("2026-09-17T00:00:00Z"), Instant.parse("2026-12-16T00:00:00Z"), 1234, 0.93, "releases");

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private DeploymentFrequencyService service;

	@Test
	void formWithoutParameters() throws Exception {
		this.mvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
			.andExpect(content().string(allOf(containsString("<html lang=\"de\">"),
					containsString("<form method=\"get\" action=\"/\">"), containsString("name=\"repo\""),
					containsString("<option value=\"30\">30 Tage</option>"),
					containsString("<option value=\"90\" selected=\"selected\">90 Tage</option>"),
					containsString("<option value=\"365\">365 Tage</option>"), not(containsString("class=\"error\"")),
					not(containsString("Deployment Frequency")))));
		verifyNoInteractions(this.service);
	}

	@Test
	void resultPageWithGermanFormatting() throws Exception {
		given(this.service.deploymentFrequency("spring-projects", "spring-boot", 365)).willReturn(RESULT);

		// Die Sprache des Browsers spielt keine Rolle.
		this.mvc.perform(get("/").param("repo", " https://github.com/spring-projects/spring-boot/ ")
			.param("days", "365")
			.locale(Locale.US)
			.header("Accept-Language", "en-US"))
			.andExpect(status().isOk())
			.andExpect(content().string(allOf(
					containsString("<a href=\"https://github.com/spring-projects/spring-boot\">spring-projects/spring-boot</a>"),
					containsString("<span>17.09.2026</span>"), containsString("<span>16.12.2026</span> (UTC)"),
					containsString("<dd>1.234</dd>"), containsString("<dd>0,93</dd>"),
					containsString("<dd>GitHub-Releases</dd>"),
					// Formular wieder sichtbar und vorbelegt
					containsString("value=\" https://github.com/spring-projects/spring-boot/ \""),
					containsString("<option value=\"365\" selected=\"selected\">365 Tage</option>"),
					containsString("<option value=\"90\">90 Tage</option>"))));
	}

	@Test
	void missingDaysDefaultsTo90() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90)).willReturn(RESULT);

		this.mvc.perform(get("/").param("repo", "owner/repo"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("<option value=\"90\" selected=\"selected\">90 Tage</option>")));
	}

	@Test
	void validDaysOutsideOptionsStaysSelected() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 7)).willReturn(RESULT);

		this.mvc.perform(get("/").param("repo", "owner/repo").param("days", "7"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("<option value=\"7\" selected=\"selected\">7 Tage</option>")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   ", "https://gitlab.com/owner/repo", "owner", "own_er/repo" })
	void invalidRepoReturns400(String repo) throws Exception {
		this.mvc.perform(get("/").param("repo", repo))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
			.andExpect(content().string(allOf(containsString("Die Eingabe ist kein GitHub-Repository."),
					containsString("Beispiel: https://github.com/spring-projects/spring-boot"),
					containsString("name=\"repo\""))));
		verifyNoInteractions(this.service);
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "366", "-1", "abc", "1.5" })
	void invalidDaysReturns400(String days) throws Exception {
		this.mvc.perform(get("/").param("repo", "owner/repo").param("days", days))
			.andExpect(status().isBadRequest())
			.andExpect(content().string(allOf(
					containsString("Der Zeitraum muss eine ganze Zahl von 1 bis 365 Tagen sein."),
					containsString("value=\"owner/repo\""))));
		verifyNoInteractions(this.service);
	}

	@Test
	void unknownRepositoryReturns404() throws Exception {
		given(this.service.deploymentFrequency("owner", "missing", 90))
			.willThrow(new RepositoryNotFoundException("owner/missing"));

		this.mvc.perform(get("/").param("repo", "owner/missing"))
			.andExpect(status().isNotFound())
			.andExpect(content().string(allOf(containsString("Repository nicht gefunden: owner/missing."),
					not(containsString("Repository not found")), not(containsString("Exception")))));
	}

	@Test
	void gitHubErrorReturns502WithoutExceptionText() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90))
			.willThrow(new GitHubApiException("GitHub API responded with 403 secret-token"));

		this.mvc.perform(get("/").param("repo", "owner/repo"))
			.andExpect(status().isBadGateway())
			.andExpect(content().string(allOf(containsString("GitHub antwortet gerade nicht wie erwartet"),
					not(containsString("responded with")), not(containsString("secret-token")),
					not(containsString("Exception")))));
	}

	@Test
	void escapesUserInput() throws Exception {
		this.mvc.perform(get("/").param("repo", "<script>alert(1)</script>").param("days", "<b>x</b>"))
			.andExpect(status().isBadRequest())
			.andExpect(content().string(allOf(not(containsString("<script>")), not(containsString("<b>")),
					containsString("&lt;script&gt;alert(1)&lt;/script&gt;"))));
	}

	@Test
	void loadsNothingFromOtherServers() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90)).willReturn(RESULT);

		this.mvc.perform(get("/").param("repo", "owner/repo"))
			.andExpect(content().string(allOf(containsString("href=\"/css/overview.css\""),
					not(containsString("src=\"http")), not(containsString("<script")),
					not(containsString("stylesheet\" href=\"http")))));
	}

}
