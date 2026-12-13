package com.codeday.rooms.booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.domain.Room;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HTTP for stories 1–3. Only translates requests; the rules live in the services. */
@RestController
@RequestMapping("/api")
public class BookingController {

	private final SearchService search;

	public BookingController(SearchService search) {
		this.search = search;
	}

	/** Story 1: free rooms that fit, for example ?date=2027-01-10&from=10:00&to=12:00&participants=4. */
	@GetMapping("/rooms/available")
	public List<Room> available(CurrentUser user,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
			@RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime from,
			@RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime to,
			@RequestParam int participants) {
		return search.findFreeRooms(user, date, from, to, participants);
	}
}
