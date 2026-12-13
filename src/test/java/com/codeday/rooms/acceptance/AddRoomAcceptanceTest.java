package com.codeday.rooms.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Story 5: an admin adds a room with building, room number and capacity. */
@Tag("pending")
class AddRoomAcceptanceTest extends AcceptanceTestBase {

    @Test
    void adminAddsRoom() {
        Result<String> r = bridge.addRoom(admin, 1, 101, 6);
        assertThat(r.ok()).isTrue();
        assertThat(r.value()).isEqualTo("1-101");
    }

    @Test
    void sameRoomNumberInDifferentBuildingsIsADifferentRoom() {
        assertThat(bridge.addRoom(admin, 1, 101, 6).ok()).isTrue();
        assertThat(bridge.addRoom(admin, 2, 101, 6).ok()).isTrue();
    }

    @Test
    void addingAnExistingRoomIsRejected() {
        bridge.addRoom(admin, 1, 101, 6);
        assertThat(bridge.addRoom(admin, 1, 101, 10).errorCode()).isEqualTo(ErrorCodes.DUPLICATE);
    }

    @Test
    void studentCannotAddRoom() {
        assertThat(bridge.addRoom(student1, 1, 101, 6).errorCode()).isEqualTo(ErrorCodes.FORBIDDEN);
    }

    @Test
    void anonymousCannotAddRoom() {
        assertThat(bridge.addRoom(null, 1, 101, 6).errorCode()).isEqualTo(ErrorCodes.UNAUTHENTICATED);
    }

    @Test
    void capacityBelowOneIsInvalid() {
        assertThat(bridge.addRoom(admin, 1, 101, 0).errorCode()).isEqualTo(ErrorCodes.INVALID);
    }
}
