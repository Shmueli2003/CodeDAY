package com.codeday.rooms.booking;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.RoomRepository;
import org.springframework.stereotype.Service;

/** Story 1: a student finds the rooms that are free at a date and time and fit the group. */
@Service
public class SearchService {

	private final RoomRepository rooms;
	private final AvailabilityRepository availability;
	private final BookingRepository bookings;
	private final Clock clock;

	public SearchService(RoomRepository rooms, AvailabilityRepository availability, BookingRepository bookings,
			Clock clock) {
		this.rooms = rooms;
		this.availability = availability;
		this.bookings = bookings;
		this.clock = clock;
	}

	/** Rooms that fit the participants, are open for the whole time and have no overlapping active booking. */
	public List<Room> findFreeRooms(CurrentUser user, LocalDate date, LocalTime from, LocalTime to,
			int participants) {
		user.require(Role.STUDENT);
		var time = BookingRules.validSlot(date, from, to, participants, clock);
		var windows = availability.findAll();
		var allBookings = bookings.findAll();
		return rooms.findAll().stream()
				.filter(room -> room.capacity() >= participants)
				.filter(room -> BookingRules.isOpen(windows, room.id(), date, time))
				.filter(room -> allBookings.stream().noneMatch(b -> BookingRules.blocks(b, room.id(), date, time)))
				.sorted(Comparator.comparingInt(Room::building).thenComparingInt(Room::number))
				.toList();
	}
}
