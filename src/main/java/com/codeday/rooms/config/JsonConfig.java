package com.codeday.rooms.config;

import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * One JSON format for the API and the data files: dates as "2027-01-10",
 * times as "10:00".
 */
@Configuration
public class JsonConfig {

	public static JsonMapper.Builder applyTo(JsonMapper.Builder builder) {
		return builder.withConfigOverride(LocalTime.class,
				override -> override.setFormat(JsonFormat.Value.forPattern("HH:mm")));
	}

	/** The mapper for code outside Spring, such as unit tests. */
	public static JsonMapper mapper() {
		return applyTo(JsonMapper.builder()).build();
	}

	@Bean
	JsonMapperBuilderCustomizer timeFormat() {
		return JsonConfig::applyTo;
	}
}
