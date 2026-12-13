package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Story 6: an admin defines on which dates and hours a room can be booked. */
@Tag("pending")
class AvailabilityAcceptanceTest extends AcceptanceTestBase {

    @Test
    @Tag("pending") // needs GET /rooms/available (story 1)
    void adminSetsAvailabilityAndRoomBecomesSearchable() {
        bridge.addRoom(admin, 1, 101, 6);
        assertThat(bridge.setAvailability(admin, 1, 101, DAY, at(8), at(12)).ok()).isTrue();
        assertThat(bridge.findFreeRooms(student1, DAY, at(9), at(10), 2).value())
                .containsExactly(new RoomRef(1, 101, 6));
    }

    @Test
    void studentCannotSetAvailability() {
        bridge.addRoom(admin, 1, 101, 6);
        assertThat(bridge.setAvailability(student1, 1, 101, DAY, at(8), at(12)).errorCode())
                .isEqualTo(ErrorCodes.FORBIDDEN);
    }

    @Test
    void availabilityForUnknownRoomIsNotFound() {
        assertThat(bridge.setAvailability(admin, 9, 999, DAY, at(8), at(12)).errorCode())
                .isEqualTo(ErrorCodes.NOT_FOUND);
    }

    @Test
    void emptyOrReversedRangeIsInvalid() {
        bridge.addRoom(admin, 1, 101, 6);
        assertThat(bridge.setAvailability(admin, 1, 101, DAY, at(12), at(12)).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
        assertThat(bridge.setAvailability(admin, 1, 101, DAY, at(12), at(8)).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
    }

    @Test
    void pastDateIsInvalid() {
        bridge.addRoom(admin, 1, 101, 6);
        assertThat(bridge.setAvailability(admin, 1, 101, YESTERDAY, at(8), at(12)).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
    }
}
