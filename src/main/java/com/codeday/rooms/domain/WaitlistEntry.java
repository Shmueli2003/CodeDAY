package com.codeday.rooms.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** A student waiting for a taken room and time (story 4). */
public record WaitlistEntry(String id, String userId, int building, int number, LocalDate date,
		LocalTime from, LocalTime to, Instant createdAt) {

	public RoomId roomId() {
		return new RoomId(building, number);
	}
}
