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

	public Room addRoom(int building, int number, int capacity) {
		if (building <= 0 || number <= 0 || capacity <= 0) {
			throw new AppException(ErrorCode.INVALID, "Building, room number and capacity must be positive");
		}
		Room room = new Room(building, number, capacity);
		return lock.inTransaction(() -> {
			List<Room> all = new ArrayList<>(rooms.findAll());
			if (all.stream().anyMatch(r -> r.id().equals(room.id()))) {
				throw new AppException(ErrorCode.DUPLICATE, "Room " + building + "-" + number + " already exists");
			}
			all.add(room);
			rooms.saveAll(all);
			return room;
		});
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
