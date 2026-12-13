package com.codeday.rooms.availability;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.room.RoomService;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.StorageLock;
import org.springframework.stereotype.Service;

/**
 * Story 6: when a room can be booked.
 *
 * <p>A new window that overlaps or touches an existing window of the same room
 * on the same day is merged with it, so the stored windows never overlap and a
 * booking only has to fit inside one of them.
 */
@Service
public class AvailabilityService {

	private static final Comparator<Availability> BY_DATE_THEN_START =
			Comparator.comparing(Availability::date).thenComparing(Availability::from);

	private final RoomService rooms;
	private final AvailabilityRepository windows;
	private final StorageLock lock;
	private final Clock clock;

	public AvailabilityService(RoomService rooms, AvailabilityRepository windows, StorageLock lock, Clock clock) {
		this.rooms = rooms;
		this.windows = windows;
		this.lock = lock;
		this.clock = clock;
	}

	public Availability addWindow(RoomId room, LocalDate date, LocalTime from, LocalTime to) {
		if (date == null || from == null || to == null) {
			throw new AppException(ErrorCode.INVALID, "date, from and to are required");
		}
		if (!from.isBefore(to)) {
			throw new AppException(ErrorCode.INVALID, "from must be before to");
		}
		if (date.isBefore(LocalDate.now(clock))) {
			throw new AppException(ErrorCode.INVALID, "date is in the past");
		}
		return lock.inTransaction(() -> {
			rooms.getRoom(room);
			LocalTime start = from;
			LocalTime end = to;
			List<Availability> kept = new ArrayList<>();
			for (Availability w : windows.findAll()) {
				boolean sameDay = w.roomId().equals(room) && w.date().equals(date);
				boolean meets = !w.to().isBefore(start) && !w.from().isAfter(end);
				if (sameDay && meets) {
					start = w.from().isBefore(start) ? w.from() : start;
					end = w.to().isAfter(end) ? w.to() : end;
				}
				else {
					kept.add(w);
				}
			}
			Availability merged = new Availability(room.building(), room.number(), date, start, end);
			kept.add(merged);
			windows.saveAll(kept);
			return merged;
		});
	}

	public List<Availability> windowsFor(RoomId room) {
		return windows.findAll().stream()
				.filter(w -> w.roomId().equals(room))
				.sorted(BY_DATE_THEN_START)
				.toList();
	}
}
