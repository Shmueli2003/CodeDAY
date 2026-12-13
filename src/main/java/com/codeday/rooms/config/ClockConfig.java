package com.codeday.rooms.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The one clock the services use for "today" and "now", on Israel time.
 * Set app.fixed-time (for example 2026-12-14T08:00) to freeze it in tests.
 */
@Configuration
public class ClockConfig {

	public static final ZoneId ZONE = ZoneId.of("Asia/Jerusalem");

	@Bean
	public Clock clock(AppProperties properties) {
		if (properties.fixedTime() != null) {
			return Clock.fixed(properties.fixedTime().atZone(ZONE).toInstant(), ZONE);
		}
		return Clock.system(ZONE);
	}
}
