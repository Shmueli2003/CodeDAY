package com.codeday.rooms.booking;

import java.time.Clock;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Supplier;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.StorageLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Story 2: a student books a free room.
 *
 * <p>Checks run in a fixed order: FORBIDDEN, INVALID, NOT_FOUND, CAPACITY,
 * NOT_AVAILABLE, OVERLAP. Everything that depends on stored data is checked
 * inside one storage transaction, so two requests for the same room and time
 * cannot both succeed, and a rejected request saves nothing.
 */
@Service
public class BookingService {

	private final RoomRepository rooms;
	private final AvailabilityRepository availability;
	private final BookingRepository bookings;
	private final StorageLock lock;
	private final Clock clock;
	private final ApplicationEventPublisher events;
	private final Supplier<String> ids;

	@Autowired
	public BookingService(RoomRepository rooms, AvailabilityRepository availability, BookingRepository bookings,
			StorageLock lock, Clock clock, ApplicationEventPublisher events) {
		this(rooms, availability, bookings, lock, clock, events, () -> UUID.randomUUID().toString());
	}

	BookingService(RoomRepository rooms, AvailabilityRepository availability, BookingRepository bookings,
			StorageLock lock, Clock clock, ApplicationEventPublisher events, Supplier<String> ids) {
		this.rooms = rooms;
		this.availability = availability;
		this.bookings = bookings;
		this.lock = lock;
		this.clock = clock;
		this.events = events;
		this.ids = ids;
	}

	public Booking book(CurrentUser user, BookingRequest request) {
		user.require(Role.STUDENT);
		if (request == null) {
			throw new AppException(ErrorCode.INVALID, "A booking request is required");
		}
		var time = BookingRules.validSlot(request.date(), request.from(), request.to(), request.participants(), clock);
		var roomId = new RoomId(request.building(), request.number());
		var label = request.building() + "-" + request.number();

		return lock.inTransaction(() -> {
			var room = rooms.findAll().stream()
					.filter(r -> r.id().equals(roomId))
					.findFirst()
					.orElseThrow(() -> new AppException(ErrorCode.NOT_FOUND, "Room " + label + " does not exist"));
			if (request.participants() > room.capacity()) {
				throw new AppException(ErrorCode.CAPACITY,
						"Room " + label + " holds " + room.capacity() + " people, not " + request.participants());
			}
			if (!BookingRules.isOpen(availability.findAll(), roomId, request.date(), time)) {
				throw new AppException(ErrorCode.NOT_AVAILABLE,
						"Room " + label + " is not open for booking at that time");
			}
			var existing = bookings.findAll();
			if (existing.stream().anyMatch(b -> BookingRules.blocks(b, roomId, request.date(), time))) {
				throw new AppException(ErrorCode.OVERLAP, "Room " + label + " is already booked at that time");
			}
			var booking = new Booking(ids.get(), user.idNumber(), request.building(), request.number(),
					request.date(), request.from(), request.to(), request.participants(), BookingStatus.ACTIVE);
			var updated = new ArrayList<>(existing);
			updated.add(booking);
			bookings.saveAll(updated);
			return booking;
		});
	}
}
