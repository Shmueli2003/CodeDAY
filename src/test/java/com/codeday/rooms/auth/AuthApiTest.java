package com.codeday.rooms.auth;

import com.codeday.rooms.storage.DataResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs against the seed users in data/seed/users.json. */
@SpringBootTest(properties = "app.data-dir=target/test-data/auth")
@AutoConfigureMockMvc
class AuthApiTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	DataResetService reset;

	@BeforeEach
	void startFromSeed() {
		reset.reset();
	}

	@Test
	void loginWithMatchingIdNumberAndEmailReturnsTheUser() throws Exception {
		mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"idNumber\":\"333333334\",\"email\":\"admin@campus.ac.il\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.idNumber").value("333333334"))
				.andExpect(jsonPath("$.email").value("admin@campus.ac.il"))
				.andExpect(jsonPath("$.firstName").isNotEmpty())
				.andExpect(jsonPath("$.lastName").isNotEmpty())
				.andExpect(jsonPath("$.role").value("ADMIN"));
	}

	@Test
	void loginWithAnotherUsersEmailIsUnauthenticated() throws Exception {
		mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"idNumber\":\"111111118\",\"email\":\"admin@campus.ac.il\"}"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}

	@Test
	void loginWithoutBodyIsInvalid() throws Exception {
		mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"));
	}

	@Test
	void meReturnsTheUserNamedByTheHeaders() throws Exception {
		mvc.perform(get("/api/me")
				.header("X-User-Id", "111111118")
				.header("X-User-Email", "dana.levi@campus.ac.il"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.idNumber").value("111111118"))
				.andExpect(jsonPath("$.role").value("STUDENT"));
	}

	@Test
	void requestWithoutHeadersIsUnauthenticated() throws Exception {
		mvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}

	@Test
	void requestWithMismatchedHeadersIsUnauthenticated() throws Exception {
		mvc.perform(get("/api/me")
				.header("X-User-Id", "111111118")
				.header("X-User-Email", "yossi.cohen@campus.ac.il"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHENTICATED"));
	}
}
