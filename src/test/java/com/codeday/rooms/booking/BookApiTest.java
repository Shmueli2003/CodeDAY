package com.codeday.rooms.booking;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** POST /api/bookings, with the clock frozen at 2026-12-14 08:00. */
@SpringBootTest(properties = { "app.data-dir=target/test-data/book-api", "app.fixed-time=2026-12-14T08:00" })
@AutoConfigureMockMvc
class BookApiTest {

	static final LocalDate DAY = LocalDate.of(2026, 12, 15);
	static final String DANA_ID = "111111118";
	static final String DANA_EMAIL = "dana.levi@campus.ac.il";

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

	@BeforeEach
	void oneRoom() {
		reset.reset();
		rooms.saveAll(List.of(new Room(12, 101, 4)));
		availability.saveAll(List.of(new Availability(12, 101, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0))));
	}

	@Test
	void bookingReturns201WithTheBooking() throws Exception {
		book(DANA_ID, DANA_EMAIL, body(12, 101, "10:00", "12:00", 3))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(not(emptyOrNullString())))
				.andExpect(jsonPath("$.userId").value(DANA_ID))
				.andExpect(jsonPath("$.building").value(12))
				.andExpect(jsonPath("$.number").value(101))
				.andExpect(jsonPath("$.date").value("2026-12-15"))
				.andExpect(jsonPath("$.from").value("10:00"))
				.andExpect(jsonPath("$.to").value("12:00"))
				.andExpect(jsonPath("$.participants").value(3))
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		assertThat(bookings.findAll()).hasSize(1);
	}

	@Test
	void withoutIdentificationIs401() throws Exception {
		mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body(12, 101, "10:00", "12:00", 3)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}

	@Test
	void adminIs403() throws Exception {
		expectError(book("333333334", "admin@campus.ac.il", body(12, 101, "10:00", "12:00", 3)), 403, "FORBIDDEN");
	}

	@Test
	void rejectionsUseTheAgreedCodes() throws Exception {
		bookings.saveAll(List.of(new Booking("b0", "222222226", 12, 101, DAY, LocalTime.of(10, 0),
				LocalTime.of(12, 0), 2, BookingStatus.ACTIVE)));

		expectError(book(DANA_ID, DANA_EMAIL, body(12, 101, "11:00", "13:00", 2)), 409, "OVERLAP");
		expectError(book(DANA_ID, DANA_EMAIL, body(12, 101, "13:00", "14:00", 5)), 400, "CAPACITY");
		expectError(book(DANA_ID, DANA_EMAIL, body(12, 101, "15:00", "17:00", 2)), 409, "NOT_AVAILABLE");
		expectError(book(DANA_ID, DANA_EMAIL, body(99, 1, "13:00", "14:00", 2)), 404, "NOT_FOUND");
		expectError(book(DANA_ID, DANA_EMAIL, body(12, 101, "14:00", "13:00", 2)), 400, "INVALID");

		assertThat(bookings.findAll()).hasSize(1);
	}

	@Test
	void malformedBodiesAre400() throws Exception {
		expectError(book(DANA_ID, DANA_EMAIL, "{"), 400, "INVALID");
		expectError(book(DANA_ID, DANA_EMAIL, body(12, 101, "25:00", "26:00", 2)), 400, "INVALID");
		expectError(book(DANA_ID, DANA_EMAIL,
				"{\"building\":12,\"date\":\"2026-12-15\",\"from\":\"10:00\",\"to\":\"12:00\",\"participants\":2}"),
				400, "INVALID");
		expectError(mvc.perform(post("/api/bookings").header("X-User-Id", DANA_ID).header("X-User-Email", DANA_EMAIL)),
				400, "INVALID");

		assertThat(bookings.findAll()).isEmpty();
	}

	private ResultActions book(String id, String email, String json) throws Exception {
		return mvc.perform(post("/api/bookings")
				.header("X-User-Id", id)
				.header("X-User-Email", email)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private static void expectError(ResultActions result, int status, String code) throws Exception {
		result.andExpect(status().is(status)).andExpect(jsonPath("$.error").value(code));
	}

	private static String body(int building, int number, String from, String to, int participants) {
		return """
				{"building":%d,"number":%d,"date":"2026-12-15","from":"%s","to":"%s","participants":%d}"""
				.formatted(building, number, from, to, participants);
	}
}
