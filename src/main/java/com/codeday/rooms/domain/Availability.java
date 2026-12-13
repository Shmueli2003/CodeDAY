package com.codeday.rooms.domain;

import java.time.LocalDate;
import java.time.LocalTime;

/** A window, set by an administrator, in which a room can be booked. */
public record Availability(int building, int number, LocalDate date, LocalTime from, LocalTime to) {

	public RoomId roomId() {
		return new RoomId(building, number);
	}
}
