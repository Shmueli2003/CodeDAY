package com.codeday.rooms.acceptance;

import java.time.LocalDate;
import java.time.LocalTime;

/** status is ACTIVE or CANCELLED. */
public record BookingView(String id, int building, int room, LocalDate date,
                          LocalTime from, LocalTime to, int participants, String status) {
}
