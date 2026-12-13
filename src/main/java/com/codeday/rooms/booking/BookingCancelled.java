package com.codeday.rooms.booking;

import com.codeday.rooms.domain.Booking;

/**
 * Published when a student cancels a booking, inside the same storage
 * transaction, right after the cancellation is saved. Listeners (the waitlist,
 * story 4) run in the same thread while the storage lock is still held.
 *
 * @param booking the booking, already with status CANCELLED
 */
public record BookingCancelled(Booking booking) {
}
