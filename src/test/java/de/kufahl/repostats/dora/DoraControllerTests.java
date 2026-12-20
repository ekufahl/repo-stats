package de.kufahl.repostats.dora;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import de.kufahl.repostats.github.GitHubApiException;
import de.kufahl.repostats.github.GitHubTimeoutException;
import de.kufahl.repostats.github.RepositoryNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DoraController.class)
class DoraControllerTests {

	private static final String URL = "/api/repos/owner/repo/dora/deployment-frequency";

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private DeploymentFrequencyService service;

	@Test
	void returnsDeploymentFrequencyWithDefaultOf90Days() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90)).willReturn(new DeploymentFrequency("owner/repo",
				Instant.parse("2026-09-17T00:00:00Z"), Instant.parse("2026-12-16T00:00:00Z"), 12, 0.93, "releases"));

		this.mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(content().json("""
				{
				  "repository": "owner/repo",
				  "from": "2026-09-17T00:00:00Z",
				  "to": "2026-12-16T00:00:00Z",
				  "deployments": 12,
				  "deploymentsPerWeek": 0.93,
				  "source": "releases"
				}
				""", JsonCompareMode.STRICT));
	}

	@ParameterizedTest
	@ValueSource(strings = { "1", "365" })
	void acceptsDaysAtBounds(String days) throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", Integer.parseInt(days))).willReturn(
				new DeploymentFrequency("owner/repo", Instant.EPOCH, Instant.EPOCH, 0, 0, "releases"));

		this.mvc.perform(get(URL).param("days", days)).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "366", "-1", "abc", "1.5" })
	void rejectsInvalidDays(String days) throws Exception {
		this.mvc.perform(get(URL).param("days", days)).andExpect(status().isBadRequest());
		verifyNoInteractions(this.service);
	}

	@Test
	void emptyDaysFallsBackToDefault() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90)).willReturn(
				new DeploymentFrequency("owner/repo", Instant.EPOCH, Instant.EPOCH, 0, 0, "releases"));

		this.mvc.perform(get(URL).param("days", "")).andExpect(status().isOk());
	}

	@Test
	void unknownRepositoryReturns404() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90))
			.willThrow(new RepositoryNotFoundException("owner/repo"));

		this.mvc.perform(get(URL)).andExpect(status().isNotFound());
	}

	@Test
	void gitHubTimeoutReturns504() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90))
			.willThrow(new GitHubTimeoutException("GitHub API did not respond in time", null));

		this.mvc.perform(get(URL)).andExpect(status().isGatewayTimeout());
	}

	@Test
	void gitHubNotReachableReturns502() throws Exception {
		given(this.service.deploymentFrequency("owner", "repo", 90))
			.willThrow(new GitHubApiException("GitHub API is not reachable", null));

		this.mvc.perform(get(URL)).andExpect(status().isBadGateway());
	}

}
