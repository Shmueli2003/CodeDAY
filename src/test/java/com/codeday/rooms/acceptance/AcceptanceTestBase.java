package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.BeforeEach;

public abstract class AcceptanceTestBase {

    protected Bridge bridge;
    protected String student1;
    protected String student2;
    protected String admin;

    @BeforeEach
    void setUpBridge() {
        bridge = Driver.getBridge();
        bridge.reset();
        student1 = bridge.login(STUDENT1_ID, STUDENT1_EMAIL).value();
        student2 = bridge.login(STUDENT2_ID, STUDENT2_EMAIL).value();
        admin = bridge.login(ADMIN_ID, ADMIN_EMAIL).value();
    }

    /** Adds a room and makes it available on the given date and hours; fails the test if setup fails. */
    protected void givenAvailableRoom(int building, int room, int capacity,
                                      LocalDate date, LocalTime from, LocalTime to) {
        assertThat(bridge.addRoom(admin, building, room, capacity).ok()).as("setup: add room").isTrue();
        assertThat(bridge.setAvailability(admin, building, room, date, from, to).ok())
                .as("setup: set availability").isTrue();
    }

    protected String givenBooking(String token, int building, int room, LocalDate date,
                                  LocalTime from, LocalTime to, int participants) {
        Result<String> r = bridge.book(token, building, room, date, from, to, participants);
        assertThat(r.ok()).as("setup: book").isTrue();
        return r.value();
    }
}
