package com.codeday.rooms.booking;

import com.codeday.rooms.domain.Booking;

/**
 * Published by the cancel (story 3) inside its storage transaction, right after
 * the cancelled booking is saved. Listeners run in the same thread and
 * transaction, so they must not throw in a normal case.
 */
public record BookingCancelled(Booking booking) {
}
