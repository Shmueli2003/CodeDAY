package com.codeday.rooms.booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.DataResetService;
import com.codeday.rooms.storage.RoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/rooms/available, with the clock frozen at 2026-12-14 08:00. */
@SpringBootTest(properties = { "app.data-dir=target/test-data/search-api", "app.fixed-time=2026-12-14T08:00" })
@AutoConfigureMockMvc
class SearchApiTest {

	static final LocalDate DAY = LocalDate.of(2026, 12, 15);

	@Autowired
	MockMvc mvc;

	@Autowired
	DataResetService reset;

	@Autowired
	RoomRepository rooms;

	@Autowired
	AvailabilityRepository availability;

	@BeforeEach
	void twoRooms() {
		reset.reset();
		rooms.saveAll(List.of(new Room(12, 101, 4), new Room(12, 102, 8)));
		availability.saveAll(List.of(
				new Availability(12, 101, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0)),
				new Availability(12, 102, DAY, LocalTime.of(8, 0), LocalTime.of(16, 0))));
	}

	@Test
	void searchReturnsFreeRoomsThatFit() throws Exception {
		mvc.perform(asDana(search("2026-12-15", "10:00", "12:00", "5")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].building").value(12))
				.andExpect(jsonPath("$[0].number").value(102))
				.andExpect(jsonPath("$[0].capacity").value(8));
	}

	@Test
	void searchWithoutIdentificationIs401() throws Exception {
		mvc.perform(search("2026-12-15", "10:00", "12:00", "2"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}

	@Test
	void adminSearchIs403() throws Exception {
		mvc.perform(search("2026-12-15", "10:00", "12:00", "2")
				.header("X-User-Id", "333333334")
				.header("X-User-Email", "admin@campus.ac.il"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("FORBIDDEN"));
	}

	@Test
	void missingOrMalformedParametersAre400() throws Exception {
		mvc.perform(asDana(get("/api/rooms/available").param("from", "10:00").param("to", "12:00")
				.param("participants", "2")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
		mvc.perform(asDana(search("15/12/2026", "10:00", "12:00", "2")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
		mvc.perform(asDana(search("2026-12-15", "25:00", "26:00", "2")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
		mvc.perform(asDana(search("2026-12-15", "10:00", "12:00", "two")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void pastOrBackwardTimeIs400() throws Exception {
		mvc.perform(asDana(search("2026-12-13", "10:00", "12:00", "2")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
		mvc.perform(asDana(search("2026-12-15", "12:00", "10:00", "2")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	private static MockHttpServletRequestBuilder search(String date, String from, String to, String participants) {
		return get("/api/rooms/available")
				.param("date", date)
				.param("from", from)
				.param("to", to)
				.param("participants", participants);
	}

	private static MockHttpServletRequestBuilder asDana(MockHttpServletRequestBuilder request) {
		return request.header("X-User-Id", "111111118").header("X-User-Email", "dana.levi@campus.ac.il");
	}
}
