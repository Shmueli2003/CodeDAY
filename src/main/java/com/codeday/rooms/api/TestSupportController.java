package com.codeday.rooms.api;

import com.codeday.rooms.storage.DataResetService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets acceptance and end-to-end tests start from a known state.
 * Exists only when app.test-mode=true.
 */
@RestController
@RequestMapping("/api/test")
@ConditionalOnProperty(name = "app.test-mode", havingValue = "true")
public class TestSupportController {

	private final DataResetService resetService;

	public TestSupportController(DataResetService resetService) {
		this.resetService = resetService;
	}

	@PostMapping("/reset")
	public ResponseEntity<Void> reset() {
		resetService.reset();
		return ResponseEntity.noContent().build();
	}
}
