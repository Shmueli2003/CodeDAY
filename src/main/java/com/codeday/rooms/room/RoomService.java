package com.codeday.rooms.room;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.StorageLock;
import org.springframework.stereotype.Service;

/** Story 5: rooms, identified by building and number together. */
@Service
public class RoomService {

	private static final Comparator<Room> BY_BUILDING_THEN_NUMBER =
			Comparator.comparingInt(Room::building).thenComparingInt(Room::number);

	private final RoomRepository rooms;
	private final StorageLock lock;

	public RoomService(RoomRepository rooms, StorageLock lock) {
		this.rooms = rooms;
		this.lock = lock;
	}

	/** The longest name, such as "CS1–CS10". */
	static final int NAME_MAX = 20;
	/** The longest type, use, furniture or technology text. */
	static final int DETAIL_MAX = 300;

	public Room addRoom(int building, int number, int capacity) {
		return addRoom(new Room(building, number, capacity));
	}

	/** Adds a room with its optional details, trimmed; a blank detail is left out. */
	public Room addRoom(Room request) {
		if (request.building() <= 0 || request.number() <= 0 || request.capacity() <= 0) {
			throw new AppException(ErrorCode.INVALID, "Building, room number and capacity must be positive");
		}
		Room room = new Room(request.building(), request.number(), request.capacity(),
				detail("name", request.name(), NAME_MAX),
				detail("title", request.title(), DETAIL_MAX),
				detail("usage", request.usage(), DETAIL_MAX),
				detail("furniture", request.furniture(), DETAIL_MAX),
				detail("technology", request.technology(), DETAIL_MAX));
		return lock.inTransaction(() -> {
			List<Room> all = new ArrayList<>(rooms.findAll());
			if (all.stream().anyMatch(r -> r.id().equals(room.id()))) {
				throw new AppException(ErrorCode.DUPLICATE,
						"Room " + room.building() + "-" + room.number() + " already exists");
			}
			all.add(room);
			rooms.saveAll(all);
			return room;
		});
	}

	private static String detail(String field, String value, int max) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String text = value.strip();
		if (text.length() > max) {
			throw new AppException(ErrorCode.INVALID, field + " must be at most " + max + " characters");
		}
		return text;
	}

	public List<Room> listRooms() {
		return rooms.findAll().stream().sorted(BY_BUILDING_THEN_NUMBER).toList();
	}

	public Room getRoom(RoomId id) {
		return rooms.findAll().stream()
				.filter(r -> r.id().equals(id))
				.findFirst()
				.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND,
						"Room " + id.building() + "-" + id.number() + " does not exist"));
	}
}
