package com.codeday.rooms.booking;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimeRangeTest {

	@Test
	void rangeMustStartBeforeItEnds() {
		assertThatThrownBy(() -> new TimeRange(t("12:00"), t("12:00")))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new TimeRange(t("13:00"), t("12:00")))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void touchingRangesDoNotOverlap() {
		assertThat(r("10:00", "12:00").overlaps(r("12:00", "14:00"))).isFalse();
		assertThat(r("12:00", "14:00").overlaps(r("10:00", "12:00"))).isFalse();
	}

	@Test
	void overlapCases() {
		var range = r("10:00", "12:00");

		assertThat(range.overlaps(r("11:00", "13:00"))).isTrue();
		assertThat(range.overlaps(r("09:00", "11:00"))).isTrue();
		assertThat(range.overlaps(r("10:00", "12:00"))).isTrue();
		assertThat(range.overlaps(r("10:30", "11:30"))).isTrue();
		assertThat(range.overlaps(r("09:00", "13:00"))).isTrue();
		assertThat(range.overlaps(r("08:00", "10:00"))).isFalse();
	}

	@Test
	void withinCases() {
		var range = r("10:00", "12:00");

		assertThat(range.within(r("10:00", "12:00"))).isTrue();
		assertThat(range.within(r("09:00", "13:00"))).isTrue();
		assertThat(range.within(r("10:30", "13:00"))).isFalse();
		assertThat(range.within(r("09:00", "11:59"))).isFalse();
	}

	@Test
	void mergeTouchingJoinsTouchingAndOverlapping() {
		var merged = TimeRange.mergeTouching(List.of(
				r("12:00", "16:00"), r("08:00", "12:00"), r("18:00", "20:00"), r("19:00", "21:00")));

		assertThat(merged).containsExactly(r("08:00", "16:00"), r("18:00", "21:00"));
		assertThat(TimeRange.mergeTouching(List.of())).isEmpty();
	}

	private static TimeRange r(String from, String to) {
		return new TimeRange(t(from), t(to));
	}

	private static LocalTime t(String time) {
		return LocalTime.parse(time);
	}
}
