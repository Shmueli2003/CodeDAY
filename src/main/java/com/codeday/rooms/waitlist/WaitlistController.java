package com.codeday.rooms.waitlist;

import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.domain.Notification;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.WaitlistEntry;
import com.codeday.rooms.waitlist.WaitlistService.JoinRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Story 4: the waitlist and the notifications it sends. */
@RestController
@RequestMapping("/api")
public class WaitlistController {

	private final WaitlistService service;

	public WaitlistController(WaitlistService service) {
		this.service = service;
	}

	/** A student waits for a room and time that is booked. */
	@PostMapping("/waitlist")
	@ResponseStatus(HttpStatus.CREATED)
	public WaitlistEntry join(CurrentUser current, @RequestBody JoinRequest request) {
		current.require(Role.STUDENT);
		return service.join(current.idNumber(), request);
	}

	/** The caller's notifications, newest first. Any role. */
	@GetMapping("/notifications")
	public List<Notification> notifications(CurrentUser current) {
		return service.notificationsOf(current.idNumber());
	}
}
