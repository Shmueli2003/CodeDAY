package com.codeday.rooms.booking;

import java.time.LocalDate;
import java.time.LocalTime;

/** What a student asks to book: a room, a date, a time range and the number of participants. */
public record BookingRequest(int building, int number, LocalDate date, LocalTime from, LocalTime to,
		int participants) {
}
