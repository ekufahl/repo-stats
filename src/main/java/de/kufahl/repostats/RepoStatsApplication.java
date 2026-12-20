package de.kufahl.repostats;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RepoStatsApplication {

	public static void main(String[] args) {
		SpringApplication.run(RepoStatsApplication.class, args);
	}

}
