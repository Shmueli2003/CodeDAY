package com.codeday.rooms.booking;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.RoomId;

/** Rules shared by searching and booking. */
final class BookingRules {

	private BookingRules() {
	}

	/** Checks the requested date, time and participants, and rejects them with INVALID. */
	static TimeRange validSlot(LocalDate date, LocalTime from, LocalTime to, int participants, Clock clock) {
		if (date == null || from == null || to == null) {
			throw invalid("Date, start time and end time are required");
		}
		if (participants < 1) {
			throw invalid("At least one participant is required");
		}
		if (!from.isBefore(to)) {
			throw invalid("The start time must be before the end time");
		}
		if (LocalDateTime.of(date, from).isBefore(LocalDateTime.now(clock))) {
			throw invalid("The requested time has already started");
		}
		return new TimeRange(from, to);
	}

	/** True when the time lies inside the room's availability that day; touching windows count as one. */
	static boolean isOpen(List<Availability> allWindows, RoomId room, LocalDate date, TimeRange time) {
		var windows = allWindows.stream()
				.filter(w -> w.roomId().equals(room) && w.date().equals(date) && w.from().isBefore(w.to()))
				.map(w -> new TimeRange(w.from(), w.to()))
				.toList();
		return TimeRange.mergeTouching(windows).stream().anyMatch(time::within);
	}

	/** True when this booking keeps the room taken at that date and time. */
	static boolean blocks(Booking booking, RoomId room, LocalDate date, TimeRange time) {
		return booking.status() == BookingStatus.ACTIVE
				&& booking.roomId().equals(room)
				&& booking.date().equals(date)
				&& new TimeRange(booking.from(), booking.to()).overlaps(time);
	}

	private static AppException invalid(String message) {
		return new AppException(ErrorCode.INVALID, message);
	}
}
