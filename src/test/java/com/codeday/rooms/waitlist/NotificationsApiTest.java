package com.codeday.rooms.waitlist;

import java.time.Instant;
import java.util.List;

import com.codeday.rooms.domain.Notification;
import com.codeday.rooms.storage.DataResetService;
import com.codeday.rooms.storage.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Story 4: every user reads their own notifications, newest first. */
@SpringBootTest(properties = { "app.data-dir=target/test-data/notifications-api", "app.fixed-time=2026-12-14T08:00" })
@AutoConfigureMockMvc
class NotificationsApiTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	DataResetService reset;

	@Autowired
	NotificationRepository notifications;

	@BeforeEach
	void startFromSeed() {
		reset.reset();
	}

	@Test
	void aStudentSeesOnlyTheirOwnNotificationsNewestFirst() throws Exception {
		notifications.saveAll(List.of(
				new Notification("n-old", "111111118", "older", Instant.parse("2026-12-14T06:00:00Z"), false),
				new Notification("n-yossi", "222222226", "not Dana's", Instant.parse("2026-12-14T06:30:00Z"), false),
				new Notification("n-new", "111111118", "newer", Instant.parse("2026-12-14T07:00:00Z"), false)));

		mvc.perform(get("/api/notifications")
				.header("X-User-Id", "111111118")
				.header("X-User-Email", "dana.levi@campus.ac.il"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].id").value("n-new"))
				.andExpect(jsonPath("$[0].message").value("newer"))
				.andExpect(jsonPath("$[0].read").value(false))
				.andExpect(jsonPath("$[0].createdAt").isNotEmpty())
				.andExpect(jsonPath("$[1].id").value("n-old"));
	}

	@Test
	void anAdministratorWithNoNotificationsGetsAnEmptyList() throws Exception {
		mvc.perform(get("/api/notifications")
				.header("X-User-Id", "333333334")
				.header("X-User-Email", "admin@campus.ac.il"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void aRequestWithoutIdentificationIsUnauthenticated() throws Exception {
		mvc.perform(get("/api/notifications"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}
}
