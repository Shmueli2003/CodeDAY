package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Story 4: join a waitlist for a taken slot and get an in-app notification when it frees up. */
@Tag("pending")
class WaitlistAcceptanceTest extends AcceptanceTestBase {

    private String bookingId;

    @BeforeEach
    void taken() {
        givenAvailableRoom(1, 101, 4, DAY, at(8), at(18));
        bookingId = givenBooking(student1, 1, 101, DAY, at(10), at(12), 2);
    }

    @Test
    void waitingStudentIsNotifiedWhenSlotIsCancelled() {
        assertThat(bridge.joinWaitlist(student2, 1, 101, DAY, at(10), at(12)).ok()).isTrue();
        assertThat(bridge.notifications(student2).value()).isEmpty();

        bridge.cancel(student1, bookingId);

        assertThat(bridge.notifications(student2).value()).hasSize(1);
    }

    @Test
    void joiningWaitlistForFreeSlotIsInvalid() {
        assertThat(bridge.joinWaitlist(student2, 1, 101, DAY, at(14), at(16)).errorCode())
                .isEqualTo(ErrorCodes.INVALID);
    }
}
