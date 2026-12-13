package com.codeday.rooms.room;

import com.codeday.rooms.storage.DataResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Stories 5 and 6 through the HTTP API, with the seed accounts. */
@SpringBootTest(properties = { "app.data-dir=target/test-data/admin", "app.fixed-time=2026-12-14T08:00" })
@AutoConfigureMockMvc
class AdminApiTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	DataResetService reset;

	@BeforeEach
	void startFromSeed() {
		reset.reset();
	}

	private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
		return request.header("X-User-Id", "333333334").header("X-User-Email", "admin@campus.ac.il");
	}

	private static MockHttpServletRequestBuilder asStudent(MockHttpServletRequestBuilder request) {
		return request.header("X-User-Id", "111111118").header("X-User-Email", "dana.levi@campus.ac.il");
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

	@Test
	void adminAddsARoom() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.building").value(72))
				.andExpect(jsonPath("$.number").value(101))
				.andExpect(jsonPath("$.capacity").value(4));

		mvc.perform(asStudent(get("/api/rooms")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].building").value(72));
	}

	@Test
	void adminAddsARoomWithItsDetails() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), """
				{"building":1,"number":103,"capacity":10,"name":"M1","title":"חדר ישיבות גדול",
				 "usage":"ישיבות ופגישות מקוונות","furniture":"שולחן גדול וכיסאות","technology":"מערכת סיסקו ספארק"}
				""")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("M1"))
				.andExpect(jsonPath("$.title").value("חדר ישיבות גדול"));

		mvc.perform(asStudent(get("/api/rooms")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("M1"))
				.andExpect(jsonPath("$[0].usage").value("ישיבות ופגישות מקוונות"))
				.andExpect(jsonPath("$[0].furniture").value("שולחן גדול וכיסאות"))
				.andExpect(jsonPath("$[0].technology").value("מערכת סיסקו ספארק"));
	}

	@Test
	void aRoomWithoutDetailsHasNoDetailFields() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").doesNotExist())
				.andExpect(jsonPath("$.usage").doesNotExist());
	}

	@Test
	void aNameThatIsTooLongIsInvalid() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"),
				"{\"building\":1,\"number\":103,\"capacity\":10,\"name\":\"" + "M".repeat(21) + "\"}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void addingTheSameRoomTwiceIsADuplicate() throws Exception {
		String room = "{\"building\":72,\"number\":101,\"capacity\":4}";
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), room))).andExpect(status().isCreated());

		mvc.perform(asAdmin(json(post("/api/admin/rooms"), room)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("DUPLICATE"));
	}

	@Test
	void missingCapacityIsInvalid() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void studentCannotAddARoom() throws Exception {
		mvc.perform(asStudent(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("FORBIDDEN"));
	}

	@Test
	void anonymousCannotAddARoom() throws Exception {
		mvc.perform(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}

	@Test
	void adminSetsAvailabilityAndAnyoneCanReadIt() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}")));

		mvc.perform(asAdmin(json(post("/api/admin/rooms/72/101/availability"),
				"{\"date\":\"2026-12-20\",\"from\":\"08:00\",\"to\":\"12:00\"}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.date").value("2026-12-20"))
				.andExpect(jsonPath("$.from").value("08:00"))
				.andExpect(jsonPath("$.to").value("12:00"));

		mvc.perform(asStudent(get("/api/rooms/72/101/availability")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].from").value("08:00"));
	}

	@Test
	void availabilityForAMissingRoomIsNotFound() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms/99/1/availability"),
				"{\"date\":\"2026-12-20\",\"from\":\"08:00\",\"to\":\"12:00\"}")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("NOT_FOUND"));
	}

	@Test
	void studentCannotSetAvailability() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}")));

		mvc.perform(asStudent(json(post("/api/admin/rooms/72/101/availability"),
				"{\"date\":\"2026-12-20\",\"from\":\"08:00\",\"to\":\"12:00\"}")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("FORBIDDEN"));
	}

	@Test
	void availabilityInThePastIsInvalid() throws Exception {
		mvc.perform(asAdmin(json(post("/api/admin/rooms"), "{\"building\":72,\"number\":101,\"capacity\":4}")));

		mvc.perform(asAdmin(json(post("/api/admin/rooms/72/101/availability"),
				"{\"date\":\"2026-12-13\",\"from\":\"08:00\",\"to\":\"12:00\"}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}
}
