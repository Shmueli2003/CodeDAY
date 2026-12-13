package com.codeday.rooms.config;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClockConfigTest {

	private static AppProperties withFixedTime(LocalDateTime fixed) {
		return new AppProperties(Path.of("data"), Path.of("data/seed"), false, fixed);
	}

	@Test
	void clockRunsOnIsraelTime() {
		Clock clock = new ClockConfig().clock(withFixedTime(null));

		assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Jerusalem"));
	}

	@Test
	void fixedTimeFreezesTheClockForTests() {
		LocalDateTime fixed = LocalDateTime.of(2026, 12, 14, 8, 0);

		Clock clock = new ClockConfig().clock(withFixedTime(fixed));

		assertThat(LocalDateTime.now(clock)).isEqualTo(fixed);
	}
}
