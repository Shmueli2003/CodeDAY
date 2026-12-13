package com.codeday.rooms.room;

import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.Room;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RoomController {

	/** Building, number and capacity are required; the details are optional. */
	public record NewRoom(Integer building, Integer number, Integer capacity,
			String name, String title, String usage, String furniture, String technology) {
	}

	private final RoomService rooms;

	public RoomController(RoomService rooms) {
		this.rooms = rooms;
	}

	/** Story 5: an administrator adds a room. */
	@PostMapping("/admin/rooms")
	@ResponseStatus(HttpStatus.CREATED)
	public Room addRoom(CurrentUser current, @RequestBody NewRoom request) {
		current.require(Role.ADMIN);
		if (request.building() == null || request.number() == null || request.capacity() == null) {
			throw new AppException(ErrorCode.INVALID, "building, number and capacity are required");
		}
		return rooms.addRoom(new Room(request.building(), request.number(), request.capacity(),
				request.name(), request.title(), request.usage(), request.furniture(), request.technology()));
	}

	/** All rooms, for any signed-in user. */
	@GetMapping("/rooms")
	public List<Room> listRooms(CurrentUser current) {
		return rooms.listRooms();
	}
}
