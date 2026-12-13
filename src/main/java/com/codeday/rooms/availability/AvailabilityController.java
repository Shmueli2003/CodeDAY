package com.codeday.rooms.availability;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.room.RoomService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AvailabilityController {

	public record NewWindow(LocalDate date, LocalTime from, LocalTime to) {
	}

	private final AvailabilityService availability;
	private final RoomService rooms;

	public AvailabilityController(AvailabilityService availability, RoomService rooms) {
		this.availability = availability;
		this.rooms = rooms;
	}

	/** Story 6: an administrator opens a room for booking on a date and time range. */
	@PostMapping("/admin/rooms/{building}/{number}/availability")
	@ResponseStatus(HttpStatus.CREATED)
	public Availability addWindow(CurrentUser current, @PathVariable int building, @PathVariable int number,
			@RequestBody NewWindow request) {
		current.require(Role.ADMIN);
		return availability.addWindow(new RoomId(building, number), request.date(), request.from(), request.to());
	}

	/** The windows of one room, for any signed-in user. */
	@GetMapping("/rooms/{building}/{number}/availability")
	public List<Availability> windows(CurrentUser current, @PathVariable int building, @PathVariable int number) {
		RoomId room = new RoomId(building, number);
		rooms.getRoom(room);
		return availability.windowsFor(room);
	}
}
