package com.codeday.rooms.config;

import java.nio.file.Path;
import java.time.LocalDateTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under "app." in application.properties.
 *
 * @param dataDir   folder with the live JSON data files
 * @param seedDir   folder with the seed files that a reset copies into dataDir
 * @param testMode  turns on POST /api/test/reset
 * @param fixedTime when set, the clock is frozen at this Israel time (for tests)
 */
@ConfigurationProperties("app")
public record AppProperties(
		@DefaultValue("data") Path dataDir,
		@DefaultValue("data/seed") Path seedDir,
		@DefaultValue("false") boolean testMode,
		LocalDateTime fixedTime) {

	@ConstructorBinding
	public AppProperties {
	}

	public AppProperties(Path dataDir, Path seedDir, boolean testMode) {
		this(dataDir, seedDir, testMode, null);
	}
}
