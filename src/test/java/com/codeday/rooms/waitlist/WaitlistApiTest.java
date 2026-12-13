package com.codeday.rooms.waitlist;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.DataResetService;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.WaitlistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Story 4: a student joins the waitlist for a room and time that someone else has booked.
 * Today is 2026-12-14 (fixed clock). Room 72-101 can be booked on 2027-01-10 from 08:00 to 16:00,
 * and Yossi has booked it from 10:00 to 12:00.
 */
@SpringBootTest(properties = { "app.data-dir=target/test-data/waitlist-api", "app.fixed-time=2026-12-14T08:00" })
@AutoConfigureMockMvc
class WaitlistApiTest {

	private static final LocalDate DAY = LocalDate.of(2027, 1, 10);

	@Autowired
	MockMvc mvc;

	@Autowired
	DataResetService reset;

	@Autowired
	RoomRepository rooms;

	@Autowired
	AvailabilityRepository availability;

	@Autowired
	BookingRepository bookings;

	@Autowired
	WaitlistRepository waitlist;

	@BeforeEach
	void roomTakenByYossiFromTenToTwelve() {
		reset.reset();
		rooms.saveAll(List.of(new Room(72, 101, 10), new Room(72, 102, 4)));
		availability.saveAll(List.of(new Availability(72, 101, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0))));
		bookings.saveAll(List.of(new Booking("b-yossi", "222222226", 72, 101, DAY,
				LocalTime.of(10, 0), LocalTime.of(12, 0), 3, BookingStatus.ACTIVE)));
	}

	private ResultActions join(String idNumber, String email, String body) throws Exception {
		return mvc.perform(post("/api/waitlist")
				.header("X-User-Id", idNumber)
				.header("X-User-Email", email)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}

	private ResultActions danaJoins(String body) throws Exception {
		return join("111111118", "dana.levi@campus.ac.il", body);
	}

	private static String request(int building, int number, String date, String from, String to) {
		return "{\"building\":%d,\"number\":%d,\"date\":\"%s\",\"from\":\"%s\",\"to\":\"%s\"}"
				.formatted(building, number, date, from, to);
	}

	@Test
	void studentJoinsTheWaitlistForATakenTime() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "10:00", "12:00"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.userId").value("111111118"))
				.andExpect(jsonPath("$.building").value(72))
				.andExpect(jsonPath("$.number").value(101))
				.andExpect(jsonPath("$.date").value("2027-01-10"))
				.andExpect(jsonPath("$.from").value("10:00"))
				.andExpect(jsonPath("$.to").value("12:00"));

		assertThat(waitlist.findAll()).singleElement().satisfies(entry -> {
			assertThat(entry.userId()).isEqualTo("111111118");
			assertThat(entry.roomId().building()).isEqualTo(72);
			assertThat(entry.from()).isEqualTo(LocalTime.of(10, 0));
		});
	}

	@Test
	void aTimeThatOnlyPartlyOverlapsTheBookingIsTaken() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "11:00", "13:00"))
				.andExpect(status().isCreated());
	}

	@Test
	void aFreeTimeIsInvalidBecauseItCanBeBookedInstead() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "13:00", "15:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));

		assertThat(waitlist.findAll()).isEmpty();
	}

	@Test
	void theHourRightAfterTheBookingIsFree() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "12:00", "14:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void aCancelledBookingDoesNotMakeTheTimeTaken() throws Exception {
		bookings.saveAll(List.of(new Booking("b-yossi", "222222226", 72, 101, DAY,
				LocalTime.of(10, 0), LocalTime.of(12, 0), 3, BookingStatus.CANCELLED)));

		danaJoins(request(72, 101, "2027-01-10", "10:00", "12:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void joiningTheSameTimeTwiceIsADuplicate() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "10:00", "12:00")).andExpect(status().isCreated());

		danaJoins(request(72, 101, "2027-01-10", "10:00", "12:00"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("DUPLICATE"));

		assertThat(waitlist.findAll()).hasSize(1);
	}

	@Test
	void anUnknownRoomIsNotFound() throws Exception {
		danaJoins(request(99, 999, "2027-01-10", "10:00", "12:00"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("NOT_FOUND"));
	}

	@Test
	void aTimeOutsideTheAvailabilityWindowIsNotAvailable() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "15:00", "17:00"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("NOT_AVAILABLE"));
	}

	@Test
	void aRoomWithNoWindowThatDayIsNotAvailable() throws Exception {
		danaJoins(request(72, 102, "2027-01-10", "10:00", "12:00"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("NOT_AVAILABLE"));
	}

	@Test
	void startNotBeforeEndIsInvalid() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "12:00", "10:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void aDateInThePastIsInvalid() throws Exception {
		danaJoins(request(72, 101, "2026-12-13", "10:00", "12:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	/** The clock stands at 2026-12-14 08:00; Yossi has the room today from 07:00 to 12:00. */
	private void roomTakenTodayFromSevenToTwelve() {
		LocalDate today = LocalDate.of(2026, 12, 14);
		availability.saveAll(List.of(new Availability(72, 102, today, LocalTime.of(6, 0), LocalTime.of(16, 0))));
		bookings.saveAll(List.of(new Booking("b-yossi-today", "222222226", 72, 102, today,
				LocalTime.of(7, 0), LocalTime.of(12, 0), 2, BookingStatus.ACTIVE)));
	}

	@Test
	void aStartEarlierTodayIsInvalid() throws Exception {
		roomTakenTodayFromSevenToTwelve();

		danaJoins(request(72, 102, "2026-12-14", "07:00", "09:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
		assertThat(waitlist.findAll()).isEmpty();
	}

	@Test
	void aStartLaterTodayCanBeJoined() throws Exception {
		roomTakenTodayFromSevenToTwelve();

		danaJoins(request(72, 102, "2026-12-14", "09:00", "11:00"))
				.andExpect(status().isCreated());
	}

	@Test
	void aMissingFieldIsInvalid() throws Exception {
		danaJoins("{\"building\":72,\"number\":101,\"date\":\"2027-01-10\",\"from\":\"10:00\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void aMalformedTimeIsInvalid() throws Exception {
		danaJoins(request(72, 101, "2027-01-10", "10", "12:00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void anAdministratorCannotJoinTheWaitlist() throws Exception {
		join("333333334", "admin@campus.ac.il", request(72, 101, "2027-01-10", "10:00", "12:00"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("FORBIDDEN"));

		assertThat(waitlist.findAll()).isEmpty();
	}

	@Test
	void aRequestWithoutIdentificationIsUnauthenticated() throws Exception {
		mvc.perform(post("/api/waitlist")
				.contentType(MediaType.APPLICATION_JSON)
				.content(request(72, 101, "2027-01-10", "10:00", "12:00")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}
}
