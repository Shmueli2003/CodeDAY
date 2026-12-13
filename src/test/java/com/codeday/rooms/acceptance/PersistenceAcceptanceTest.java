package com.codeday.rooms.acceptance;

import static com.codeday.rooms.acceptance.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.codeday.rooms.StudyRoomsApplication;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Changes made through the API survive a restart: the app is stopped and started again
 * on the same data folder, without a reset in between.
 */
@Tag("pending") // needs stories 1, 5, 6; the booking tests also need 2 and 3
class PersistenceAcceptanceTest {

    private static final String DATA_DIR = "target/test-data/acceptance-restart";

    private boolean firstRun;

    @BeforeEach
    void freshData() {
        firstRun = true;
    }

    @Test
    void roomAndAvailabilitySurviveARestart() {
        withRunningApp(bridge -> {
            String admin = bridge.login(ADMIN_ID, ADMIN_EMAIL).value();
            assertThat(bridge.addRoom(admin, 1, 101, 4).ok()).isTrue();
            assertThat(bridge.setAvailability(admin, 1, 101, DAY, at(8), at(18)).ok()).isTrue();
        });

        withRunningApp(bridge -> {
            String admin = bridge.login(ADMIN_ID, ADMIN_EMAIL).value();
            String student = bridge.login(STUDENT1_ID, STUDENT1_EMAIL).value();
            assertThat(bridge.addRoom(admin, 1, 101, 4).errorCode()).as("room kept").isEqualTo(ErrorCodes.DUPLICATE);
            assertThat(bridge.findFreeRooms(student, DAY, at(14), at(16), 2).value()).as("availability kept")
                    .containsExactly(new RoomRef(1, 101, 4));
        });
    }

    @Test
    @Tag("pending") // needs stories 2 and 3
    void roomsAvailabilityAndBookingsSurviveARestart() {
        String[] bookingId = new String[1];
        withRunningApp(bridge -> {
            String admin = bridge.login(ADMIN_ID, ADMIN_EMAIL).value();
            String student = bridge.login(STUDENT1_ID, STUDENT1_EMAIL).value();
            assertThat(bridge.addRoom(admin, 1, 101, 4).ok()).isTrue();
            assertThat(bridge.setAvailability(admin, 1, 101, DAY, at(8), at(18)).ok()).isTrue();
            bookingId[0] = bridge.book(student, 1, 101, DAY, at(10), at(12), 2).value();
            assertThat(bookingId[0]).isNotNull();
        });

        withRunningApp(bridge -> {
            String admin = bridge.login(ADMIN_ID, ADMIN_EMAIL).value();
            String student = bridge.login(STUDENT1_ID, STUDENT1_EMAIL).value();
            assertThat(bridge.addRoom(admin, 1, 101, 4).errorCode()).as("room kept").isEqualTo(ErrorCodes.DUPLICATE);
            assertThat(bridge.myBookings(student).value()).as("booking kept")
                    .extracting(BookingView::id).containsExactly(bookingId[0]);
            assertThat(bridge.findFreeRooms(student, DAY, at(14), at(16), 2).value()).as("availability kept")
                    .containsExactly(new RoomRef(1, 101, 4));
            assertThat(bridge.book(student, 1, 101, DAY, at(11), at(13), 2).errorCode())
                    .as("kept booking still blocks").isEqualTo(ErrorCodes.OVERLAP);
        });
    }

    @Test
    @Tag("pending") // needs stories 2 and 3
    void cancellationSurvivesARestart() {
        String[] bookingId = new String[1];
        withRunningApp(bridge -> {
            String admin = bridge.login(ADMIN_ID, ADMIN_EMAIL).value();
            String student = bridge.login(STUDENT1_ID, STUDENT1_EMAIL).value();
            bridge.addRoom(admin, 1, 101, 4);
            bridge.setAvailability(admin, 1, 101, DAY, at(8), at(18));
            bookingId[0] = bridge.book(student, 1, 101, DAY, at(10), at(12), 2).value();
            assertThat(bridge.cancel(student, bookingId[0]).ok()).isTrue();
        });

        withRunningApp(bridge -> {
            String student = bridge.login(STUDENT1_ID, STUDENT1_EMAIL).value();
            assertThat(bridge.myBookings(student).value())
                    .singleElement().extracting(BookingView::status).isEqualTo("CANCELLED");
        });
    }

    /** Starts the app on a random port, resets the data only on the first start, runs the steps, stops it. */
    private void withRunningApp(Consumer<Bridge> steps) {
        try (ConfigurableApplicationContext app = new SpringApplicationBuilder(StudyRoomsApplication.class)
                .run("--server.port=0", "--app.data-dir=" + DATA_DIR, "--app.test-mode=true",
                        "--app.fixed-time=2026-12-14T08:00")) {
            int port = ((WebServerApplicationContext) app).getWebServer().getPort();
            Bridge bridge = Driver.getBridge("http://localhost:" + port);
            if (firstRun) {
                bridge.reset();
                firstRun = false;
            }
            steps.accept(bridge);
        }
    }
}
