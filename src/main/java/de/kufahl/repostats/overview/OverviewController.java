package de.kufahl.repostats.overview;

import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

import de.kufahl.repostats.dora.DeploymentFrequencyService;
import de.kufahl.repostats.github.GitHubApiException;
import de.kufahl.repostats.github.GitHubRepository;
import de.kufahl.repostats.github.RepositoryNotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

/**
 * Übersichtsseite: Repository eingeben, Kennzahlen sehen.
 */
@Controller
class OverviewController {

	static final int DEFAULT_DAYS = 90;

	static final List<Integer> DAY_OPTIONS = List.of(30, DEFAULT_DAYS, 365);

	static final String INVALID_REPOSITORY = "Die Eingabe ist kein GitHub-Repository. Beispiel: "
			+ "https://github.com/spring-projects/spring-boot oder spring-projects/spring-boot";

	static final String INVALID_DAYS = "Der Zeitraum muss eine ganze Zahl von 1 bis 365 Tagen sein.";

	static final String GITHUB_ERROR = "GitHub antwortet gerade nicht wie erwartet, z.B. wegen eines Rate-Limits. "
			+ "Bitte später erneut versuchen.";

	private final DeploymentFrequencyService deploymentFrequencyService;

	OverviewController(DeploymentFrequencyService deploymentFrequencyService) {
		this.deploymentFrequencyService = deploymentFrequencyService;
	}

	@GetMapping("/")
	ModelAndView overview(@RequestParam(required = false) String repo, @RequestParam(required = false) String days) {
		Optional<Integer> parsedDays = parseDays(days);
		int selectedDays = parsedDays.orElse(DEFAULT_DAYS);
		ModelAndView page = new ModelAndView("overview");
		page.addObject("repo", (repo != null) ? repo : "");
		page.addObject("days", selectedDays);
		page.addObject("dayOptions", dayOptions(selectedDays));

		Optional<GitHubRepository> repository = (repo != null) ? GitHubRepository.parse(repo) : Optional.empty();
		if (repo != null && repository.isEmpty()) {
			return error(page, HttpStatus.BAD_REQUEST, INVALID_REPOSITORY);
		}
		if (parsedDays.isEmpty()) {
			return error(page, HttpStatus.BAD_REQUEST, INVALID_DAYS);
		}
		if (repository.isEmpty()) {
			return page;
		}

		GitHubRepository gitHubRepository = repository.get();
		try {
			page.addObject("deploymentFrequency", DeploymentFrequencyView.of(this.deploymentFrequencyService
				.deploymentFrequency(gitHubRepository.owner(), gitHubRepository.name(), selectedDays)));
			page.addObject("repository", gitHubRepository);
			return page;
		}
		catch (RepositoryNotFoundException ex) {
			// Bewusst nicht ex.getMessage(): Auf der Seite erscheinen keine Exception-Texte.
			return error(page, HttpStatus.NOT_FOUND, "Repository nicht gefunden: " + gitHubRepository.fullName()
					+ ". Es existiert nicht oder ist nicht öffentlich.");
		}
		catch (GitHubApiException ex) {
			return error(page, HttpStatus.BAD_GATEWAY, GITHUB_ERROR);
		}
	}

	/**
	 * @return die Anzahl Tage, leer bei ungültigem Wert; fehlt der Parameter oder ist er leer, gilt 90
	 */
	static Optional<Integer> parseDays(String days) {
		if (days == null || days.isBlank()) {
			return Optional.of(DEFAULT_DAYS);
		}
		try {
			int value = Integer.parseInt(days.strip());
			return (value >= 1 && value <= 365) ? Optional.of(value) : Optional.empty();
		}
		catch (NumberFormatException ex) {
			return Optional.empty();
		}
	}

	/**
	 * Ein gültiger Wert aus einer geteilten URL, der nicht in der Auswahl steht, wird ergänzt, damit er vorbelegt
	 * bleibt.
	 */
	private static List<Integer> dayOptions(int selectedDays) {
		TreeSet<Integer> options = new TreeSet<>(DAY_OPTIONS);
		options.add(selectedDays);
		return List.copyOf(options);
	}

	private static ModelAndView error(ModelAndView page, HttpStatus status, String message) {
		page.setStatus(status);
		page.addObject("error", message);
		return page;
	}

}
