package com.codeday.rooms.booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.DataResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/bookings/mine and DELETE /api/bookings/{id}. */
@SpringBootTest(properties = { "app.data-dir=target/test-data/my-bookings-api", "app.fixed-time=2026-12-14T08:00" })
@AutoConfigureMockMvc
class MyBookingsApiTest {

	static final LocalDate DAY = LocalDate.of(2026, 12, 15);

	@Autowired
	MockMvc mvc;

	@Autowired
	DataResetService reset;

	@Autowired
	BookingRepository bookings;

	@BeforeEach
	void twoBookings() {
		reset.reset();
		bookings.saveAll(List.of(
				booking("dana-1", "111111118", "14:00", "16:00"),
				booking("dana-2", "111111118", "10:00", "12:00"),
				booking("yossi-1", "222222226", "12:00", "14:00")));
	}

	@Test
	void mineListsOnlyTheCallersBookingsInTimeOrder() throws Exception {
		mvc.perform(asDana(get("/api/bookings/mine")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].id").value("dana-2"))
				.andExpect(jsonPath("$[0].from").value("10:00"))
				.andExpect(jsonPath("$[0].status").value("ACTIVE"))
				.andExpect(jsonPath("$[1].id").value("dana-1"));
	}

	@Test
	void mineWithoutValidIdentificationIs401() throws Exception {
		expectError(mvc.perform(get("/api/bookings/mine")), 401, "UNAUTHENTICATED");
		expectError(mvc.perform(get("/api/bookings/mine").header("X-User-Id", "not-a-token").header("X-User-Email", "")),
				401, "UNAUTHENTICATED");
	}

	@Test
	void adminMineIs403() throws Exception {
		expectError(mvc.perform(asAdmin(get("/api/bookings/mine"))), 403, "FORBIDDEN");
	}

	@Test
	void cancelReturns204AndTheBookingShowsAsCancelled() throws Exception {
		mvc.perform(asDana(delete("/api/bookings/dana-2")))
				.andExpect(status().isNoContent());

		mvc.perform(asDana(get("/api/bookings/mine")))
				.andExpect(jsonPath("$[0].id").value("dana-2"))
				.andExpect(jsonPath("$[0].status").value("CANCELLED"));
	}

	@Test
	void cancelRejections() throws Exception {
		expectError(mvc.perform(asDana(delete("/api/bookings/yossi-1"))), 403, "FORBIDDEN");
		expectError(mvc.perform(asDana(delete("/api/bookings/no-such-booking"))), 404, "NOT_FOUND");
		expectError(mvc.perform(asAdmin(delete("/api/bookings/dana-1"))), 403, "FORBIDDEN");
		expectError(mvc.perform(delete("/api/bookings/dana-1")), 401, "UNAUTHENTICATED");

		mvc.perform(asDana(delete("/api/bookings/dana-1"))).andExpect(status().isNoContent());
		expectError(mvc.perform(asDana(delete("/api/bookings/dana-1"))), 409, "ALREADY_CANCELLED");

		assertThat(bookings.findAll()).filteredOn(b -> b.status() == BookingStatus.CANCELLED)
				.extracting(Booking::id).containsExactly("dana-1");
	}

	private static Booking booking(String id, String userId, String from, String to) {
		return new Booking(id, userId, 12, 101, DAY, LocalTime.parse(from), LocalTime.parse(to), 2,
				BookingStatus.ACTIVE);
	}

	private static MockHttpServletRequestBuilder asDana(MockHttpServletRequestBuilder request) {
		return request.header("X-User-Id", "111111118").header("X-User-Email", "dana.levi@campus.ac.il");
	}

	private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
		return request.header("X-User-Id", "333333334").header("X-User-Email", "admin@campus.ac.il");
	}

	private static void expectError(ResultActions result, int status, String code) throws Exception {
		result.andExpect(status().is(status)).andExpect(jsonPath("$.error").value(code));
	}
}
