package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class LoginAcceptanceTest extends AcceptanceTestBase {

    @Test
    void registeredStudentWithMatchingIdAndEmailLogsIn() {
        Result<String> r = bridge.login(STUDENT1_ID, STUDENT1_EMAIL);
        assertThat(r.ok()).isTrue();
        assertThat(r.value()).isNotBlank();
    }

    @Test
    void idOfOneUserWithEmailOfAnotherIsRejected() {
        Result<String> r = bridge.login(STUDENT1_ID, STUDENT2_EMAIL);
        assertThat(r.errorCode()).isEqualTo(ErrorCodes.UNAUTHENTICATED);
    }

    @Test
    void unknownUserIsRejected() {
        Result<String> r = bridge.login("999999998", "nobody@campus.ac.il");
        assertThat(r.errorCode()).isEqualTo(ErrorCodes.UNAUTHENTICATED);
    }

    @Test
    @Tag("pending") // needs GET /bookings/mine (story 3)
    void operationWithInvalidTokenIsUnauthenticated() {
        Result<?> r = bridge.myBookings("not-a-token");
        assertThat(r.errorCode()).isEqualTo(ErrorCodes.UNAUTHENTICATED);
    }
}
