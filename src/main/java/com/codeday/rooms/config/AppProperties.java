package com.codeday.rooms.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under "app." in application.properties.
 *
 * @param dataDir  folder with the live JSON data files
 * @param seedDir  folder with the seed files that a reset copies into dataDir
 * @param testMode turns on POST /api/test/reset
 */
@ConfigurationProperties("app")
public record AppProperties(
		@DefaultValue("data") Path dataDir,
		@DefaultValue("data/seed") Path seedDir,
		@DefaultValue("false") boolean testMode) {
}
