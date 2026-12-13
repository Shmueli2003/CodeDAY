package com.codeday.rooms.booking;

import com.codeday.rooms.domain.Booking;

/**
 * Published by the cancel (story 3) inside its storage transaction, right after
 * the cancelled booking is saved. Listeners (the waitlist, story 4) run in the
 * same thread while the storage lock is still held, so they must not throw in a
 * normal case.
 *
 * @param booking the booking, already with status CANCELLED
 */
public record BookingCancelled(Booking booking) {
}
