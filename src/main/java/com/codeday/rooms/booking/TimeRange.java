package com.codeday.rooms.booking;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A half-open time range [from, to) within one day: 10:00–12:00 and
 * 12:00–14:00 touch but do not overlap.
 *
 * <p>Callers validate user input first and reject it with INVALID; the
 * constructor only guards against a programming error.
 */
public record TimeRange(LocalTime from, LocalTime to) {

	public TimeRange {
		if (from == null || to == null || !from.isBefore(to)) {
			throw new IllegalArgumentException("A time range must start before it ends: " + from + "–" + to);
		}
	}

	public boolean overlaps(TimeRange other) {
		return from.isBefore(other.to) && other.from.isBefore(to);
	}

	public boolean within(TimeRange outer) {
		return !from.isBefore(outer.from) && !to.isAfter(outer.to);
	}

	/** Sorts the ranges and joins those that overlap or touch, so 08–12 and 12–16 become 08–16. */
	public static List<TimeRange> mergeTouching(List<TimeRange> ranges) {
		var sorted = ranges.stream().sorted(Comparator.comparing(TimeRange::from)).toList();
		var merged = new ArrayList<TimeRange>();
		for (var range : sorted) {
			var last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
			if (last != null && !range.from.isAfter(last.to)) {
				var end = range.to.isAfter(last.to) ? range.to : last.to;
				merged.set(merged.size() - 1, new TimeRange(last.from, end));
			}
			else {
				merged.add(range);
			}
		}
		return List.copyOf(merged);
	}
}
