package com.codeday.rooms.common;

import java.time.LocalDate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiExceptionHandlerTest {

	record Body(int number) {
	}

	@RestController
	static class SampleController {

		@GetMapping("/throw/{code}")
		void fail(@PathVariable ErrorCode code) {
			throw new AppException(code, "it failed: " + code);
		}

		@GetMapping("/needs-date")
		String needsDate(@RequestParam LocalDate date) {
			return date.toString();
		}

		@PostMapping("/needs-body")
		String needsBody(@RequestBody Body body) {
			return "ok";
		}

		@GetMapping("/bug")
		String bug() {
			throw new IllegalStateException("secret internal detail");
		}
	}

	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SampleController())
			.setControllerAdvice(new ApiExceptionHandler())
			.build();

	@ParameterizedTest
	@CsvSource({
			"UNAUTHENTICATED, 401",
			"FORBIDDEN, 403",
			"NOT_FOUND, 404",
			"INVALID, 400",
			"CAPACITY, 400",
			"NOT_AVAILABLE, 409",
			"OVERLAP, 409",
			"ALREADY_CANCELLED, 409",
			"DUPLICATE, 409" })
	void eachErrorCodeHasItsStatusAndTheSameBody(ErrorCode code, int httpStatus) throws Exception {
		mvc.perform(get("/throw/" + code))
				.andExpect(status().is(httpStatus))
				.andExpect(jsonPath("$.error").value(code.name()))
				.andExpect(jsonPath("$.message").value("it failed: " + code));
	}

	@Test
	void unexpectedErrorIsA500InTheSameFormatWithoutInternalDetails() throws Exception {
		mvc.perform(get("/bug"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.error").value("INTERNAL"))
				.andExpect(jsonPath("$.message").value("Unexpected server error"));
	}

	@Test
	void unknownPathStaysAPlain404() throws Exception {
		mvc.perform(get("/no-such-endpoint"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").doesNotExist());
	}

	@Test
	void wrongMethodStaysA405() throws Exception {
		mvc.perform(post("/bug"))
				.andExpect(status().isMethodNotAllowed());
	}

	@Test
	void missingParameterIsInvalidWithAShortMessage() throws Exception {
		mvc.perform(get("/needs-date"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"))
				.andExpect(jsonPath("$.message").value("Missing parameter: date"));
	}

	@Test
	void malformedParameterIsInvalidWithAShortMessage() throws Exception {
		mvc.perform(get("/needs-date").param("date", "not-a-date"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"))
				.andExpect(jsonPath("$.message").value("Invalid value for date"));
	}

	@Test
	void malformedJsonIsInvalidWithAShortMessage() throws Exception {
		mvc.perform(post("/needs-body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("INVALID"))
				.andExpect(jsonPath("$.message").value("Request body is missing or is not valid JSON"));
	}
}
