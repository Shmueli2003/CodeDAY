package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Story 1: find a free room for a date, hour range and number of participants. */
@Tag("pending")
class FindRoomAcceptanceTest extends AcceptanceTestBase {

    @Test
    void findsRoomsAvailableAndBigEnoughSortedByBuildingThenRoom() {
        givenAvailableRoom(2, 101, 8, DAY, at(8), at(18));
        givenAvailableRoom(1, 205, 8, DAY, at(8), at(18));
        givenAvailableRoom(1, 101, 8, DAY, at(8), at(18));

        assertThat(bridge.findFreeRooms(student1, DAY, at(10), at(12), 4).value())
                .containsExactly(new RoomRef(1, 101, 8), new RoomRef(1, 205, 8), new RoomRef(2, 101, 8));
    }

    @Test
    void roomTooSmallIsNotOffered() {
        givenAvailableRoom(1, 101, 2, DAY, at(8), at(18));
        assertThat(bridge.findFreeRooms(student1, DAY, at(10), at(12), 3).value()).isEmpty();
    }

    @Test
    void roomOutsideAvailabilityIsNotOffered() {
        givenAvailableRoom(1, 101, 8, DAY, at(8), at(12));
        assertThat(bridge.findFreeRooms(student1, DAY, at(11), at(13), 2).value()).isEmpty();
    }

    @Test
    @Tag("pending") // needs POST /bookings (story 2)
    void roomWithOverlappingBookingIsNotOffered() {
        givenAvailableRoom(1, 101, 8, DAY, at(8), at(18));
        givenBooking(student2, 1, 101, DAY, at(11), at(13), 2);
        assertThat(bridge.findFreeRooms(student1, DAY, at(10), at(12), 2).value()).isEmpty();
    }

    @Test
    @Tag("pending") // needs POST /bookings (story 2)
    void adjacentBookingDoesNotBlock() {
        givenAvailableRoom(1, 101, 8, DAY, at(8), at(18));
        givenBooking(student2, 1, 101, DAY, at(10), at(12), 2);
        assertThat(bridge.findFreeRooms(student1, DAY, at(12), at(14), 2).value())
                .containsExactly(new RoomRef(1, 101, 8));
    }

    @Test
    void invalidRangeIsRejected() {
        assertThat(bridge.findFreeRooms(student1, DAY, at(12), at(10), 2).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
    }
}
