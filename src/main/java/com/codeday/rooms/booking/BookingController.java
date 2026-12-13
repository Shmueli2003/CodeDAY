package com.codeday.rooms.booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.Room;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HTTP for stories 1–3. Only translates requests; the rules live in the services. */
@RestController
@RequestMapping("/api")
public class BookingController {

	private final SearchService search;
	private final BookingService bookings;

	public BookingController(SearchService search, BookingService bookings) {
		this.search = search;
		this.bookings = bookings;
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

	/** Story 2: books a room; the booking in the response is the confirmation. */
	@PostMapping("/bookings")
	@ResponseStatus(HttpStatus.CREATED)
	public Booking book(CurrentUser user, @RequestBody BookingRequest request) {
		return bookings.book(user, request);
	}

	/** Story 3: my bookings, active and cancelled. */
	@GetMapping("/bookings/mine")
	public List<Booking> mine(CurrentUser user) {
		return bookings.myBookings(user);
	}

	/** Story 3: cancels one of my bookings. */
	@DeleteMapping("/bookings/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void cancel(CurrentUser user, @PathVariable String id) {
		bookings.cancel(user, id);
	}
}
