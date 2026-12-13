package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Story 3: see my bookings and cancel one I no longer need. */
@Tag("pending")
class CancelAcceptanceTest extends AcceptanceTestBase {

    private String bookingId;

    @BeforeEach
    void booked() {
        givenAvailableRoom(1, 101, 4, DAY, at(8), at(18));
        bookingId = givenBooking(student1, 1, 101, DAY, at(10), at(12), 2);
    }

    @Test
    void ownerCancelsAndBookingShowsAsCancelled() {
        assertThat(bridge.cancel(student1, bookingId).ok()).isTrue();
        assertThat(bridge.myBookings(student1).value())
                .singleElement().extracting(BookingView::status).isEqualTo("CANCELLED");
    }

    @Test
    void cancelledBookingFreesTheRoom() {
        bridge.cancel(student1, bookingId);
        assertThat(bridge.book(student2, 1, 101, DAY, at(10), at(12), 2).ok()).isTrue();
    }

    @Test
    void cannotCancelSomeoneElsesBooking() {
        assertThat(bridge.cancel(student2, bookingId).errorCode()).isEqualTo(ErrorCodes.FORBIDDEN);
        assertThat(bridge.myBookings(student1).value())
                .singleElement().extracting(BookingView::status).isEqualTo("ACTIVE");
    }

    @Test
    void cancellingTwiceIsRejected() {
        bridge.cancel(student1, bookingId);
        assertThat(bridge.cancel(student1, bookingId).errorCode()).isEqualTo(ErrorCodes.ALREADY_CANCELLED);
    }

    @Test
    void unknownBookingIsNotFound() {
        assertThat(bridge.cancel(student1, "no-such-booking").errorCode()).isEqualTo(ErrorCodes.NOT_FOUND);
    }

    @Test
    void myBookingsShowsOnlyMine() {
        givenBooking(student2, 1, 101, DAY, at(14), at(16), 2);
        assertThat(bridge.myBookings(student1).value()).hasSize(1);
        assertThat(bridge.myBookings(student2).value()).hasSize(1);
    }
}
