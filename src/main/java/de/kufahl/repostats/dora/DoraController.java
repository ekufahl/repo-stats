package de.kufahl.repostats.dora;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/repos/{owner}/{repo}/dora")
class DoraController {

	private final DeploymentFrequencyService deploymentFrequencyService;

	DoraController(DeploymentFrequencyService deploymentFrequencyService) {
		this.deploymentFrequencyService = deploymentFrequencyService;
	}

	@GetMapping("/deployment-frequency")
	DeploymentFrequency deploymentFrequency(@PathVariable String owner, @PathVariable String repo,
			@RequestParam(defaultValue = "90") @Min(1) @Max(365) int days) {
		return this.deploymentFrequencyService.deploymentFrequency(owner, repo, days);
	}

}
