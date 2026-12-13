package com.codeday.rooms.api;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TestResetEndpointTest {

	@Nested
	@SpringBootTest(properties = { "app.data-dir=target/test-data/reset-on", "app.test-mode=true" })
	@AutoConfigureMockMvc
	class InTestMode {

		@Autowired
		MockMvc mvc;

		@Test
		void dataFolderIsFilledFromSeedOnStartup() {
			assertThat(Path.of("target/test-data/reset-on/users.json")).exists();
		}

		@Test
		void resetRestoresTheSeedData() throws Exception {
			Path bookings = Path.of("target/test-data/reset-on/bookings.json");
			Files.writeString(bookings, "[{\"id\":\"left-over\"}]");

			mvc.perform(post("/api/test/reset")).andExpect(status().isNoContent());

			assertThat(Files.readString(bookings)).isEqualTo(Files.readString(Path.of("data/seed/bookings.json")));
		}
	}

	@Nested
	@SpringBootTest(properties = { "app.data-dir=target/test-data/reset-off", "app.test-mode=false" })
	@AutoConfigureMockMvc
	class OutsideTestMode {

		@Autowired
		MockMvc mvc;

		@Test
		void resetDoesNotExist() throws Exception {
			mvc.perform(post("/api/test/reset")).andExpect(status().isNotFound());
		}
	}
}
