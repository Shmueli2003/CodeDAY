package com.codeday.rooms.domain;

import java.time.LocalDate;
import java.time.LocalTime;

/** userId is the booking student's ID number. */
public record Booking(String id, String userId, int building, int number, LocalDate date,
		LocalTime from, LocalTime to, int participants, BookingStatus status) {

	public RoomId roomId() {
		return new RoomId(building, number);
	}
}
