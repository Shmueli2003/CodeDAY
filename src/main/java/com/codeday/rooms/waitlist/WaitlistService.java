package com.codeday.rooms.waitlist;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.codeday.rooms.booking.BookingCancelled;
import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Notification;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.domain.WaitlistEntry;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.NotificationRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.StorageLock;
import com.codeday.rooms.storage.WaitlistRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Story 4: students wait for a room and time that is booked, and are told when
 * it becomes free.
 *
 * <p>Times are half-open: 10:00–12:00 and 12:00–14:00 do not overlap.
 */
@Service
public class WaitlistService {

	public record JoinRequest(Integer building, Integer number, LocalDate date, LocalTime from, LocalTime to) {
	}

	private final RoomRepository rooms;
	private final AvailabilityRepository availability;
	private final BookingRepository bookings;
	private final WaitlistRepository waitlist;
	private final NotificationRepository notifications;
	private final StorageLock lock;
	private final Clock clock;

	public WaitlistService(RoomRepository rooms, AvailabilityRepository availability, BookingRepository bookings,
			WaitlistRepository waitlist, NotificationRepository notifications, StorageLock lock, Clock clock) {
		this.rooms = rooms;
		this.availability = availability;
		this.bookings = bookings;
		this.waitlist = waitlist;
		this.notifications = notifications;
		this.lock = lock;
		this.clock = clock;
	}

	/**
	 * Puts a student on the waitlist for a time that someone else has booked.
	 * A free time is rejected as INVALID, since the student can book it instead.
	 */
	public WaitlistEntry join(String userId, JoinRequest request) {
		if (request == null || request.building() == null || request.number() == null || request.date() == null
				|| request.from() == null || request.to() == null) {
			throw new AppException(ErrorCode.INVALID, "building, number, date, from and to are required");
		}
		if (!request.from().isBefore(request.to())) {
			throw new AppException(ErrorCode.INVALID, "The start time must be before the end time");
		}
		if (LocalDateTime.of(request.date(), request.from()).isBefore(LocalDateTime.now(clock))) {
			throw new AppException(ErrorCode.INVALID, "The start time has already passed");
		}
		RoomId room = new RoomId(request.building(), request.number());
		LocalDate date = request.date();
		LocalTime from = request.from();
		LocalTime to = request.to();

		return lock.inTransaction(() -> {
			if (rooms.findAll().stream().noneMatch(r -> r.id().equals(room))) {
				throw new AppException(ErrorCode.NOT_FOUND, "Room " + name(room) + " does not exist");
			}
			boolean insideWindow = availability.findAll().stream()
					.anyMatch(a -> a.roomId().equals(room) && a.date().equals(date)
							&& !a.from().isAfter(from) && !a.to().isBefore(to));
			if (!insideWindow) {
				throw new AppException(ErrorCode.NOT_AVAILABLE, "Room " + name(room) + " cannot be booked at that time");
			}
			boolean taken = bookings.findAll().stream()
					.anyMatch(b -> b.status() == BookingStatus.ACTIVE && b.roomId().equals(room)
							&& b.date().equals(date) && overlaps(from, to, b.from(), b.to()));
			if (!taken) {
				throw new AppException(ErrorCode.INVALID, "Room " + name(room) + " is free at that time, book it instead");
			}
			List<WaitlistEntry> all = new ArrayList<>(waitlist.findAll());
			boolean alreadyWaiting = all.stream()
					.anyMatch(e -> e.userId().equals(userId) && e.roomId().equals(room) && e.date().equals(date)
							&& e.from().equals(from) && e.to().equals(to));
			if (alreadyWaiting) {
				throw new AppException(ErrorCode.DUPLICATE, "You are already on the waitlist for that time");
			}
			WaitlistEntry entry = new WaitlistEntry(UUID.randomUUID().toString(), userId, room.building(),
					room.number(), date, from, to, clock.instant());
			all.add(entry);
			waitlist.saveAll(all);
			return entry;
		});
	}

	/**
	 * Tells every student waiting for the cancelled booking's room and day, whose
	 * time overlaps it and is now completely free, and takes them off the
	 * waitlist. The cancelled booking never counts as taking the time, whether or
	 * not it was saved as cancelled before this runs.
	 */
	@EventListener
	public void on(BookingCancelled event) {
		Booking cancelled = event.booking();
		lock.run(() -> {
			List<Booking> stillBooked = bookings.findAll().stream()
					.filter(b -> b.status() == BookingStatus.ACTIVE && !b.id().equals(cancelled.id())
							&& b.roomId().equals(cancelled.roomId()) && b.date().equals(cancelled.date()))
					.toList();
			List<WaitlistEntry> all = waitlist.findAll();
			List<WaitlistEntry> freed = all.stream()
					.filter(e -> e.roomId().equals(cancelled.roomId()) && e.date().equals(cancelled.date())
							&& overlaps(e.from(), e.to(), cancelled.from(), cancelled.to())
							&& stillBooked.stream().noneMatch(b -> overlaps(e.from(), e.to(), b.from(), b.to())))
					.toList();
			if (freed.isEmpty()) {
				return;
			}
			Instant now = clock.instant();
			List<Notification> updated = new ArrayList<>(notifications.findAll());
			for (WaitlistEntry entry : freed) {
				updated.add(new Notification(UUID.randomUUID().toString(), entry.userId(), freedMessage(entry), now, false));
			}
			notifications.saveAll(updated);
			waitlist.saveAll(all.stream().filter(e -> !freed.contains(e)).toList());
		});
	}

	/** The user's notifications, newest first. */
	public List<Notification> notificationsOf(String userId) {
		return notifications.findAll().stream()
				.filter(n -> n.userId().equals(userId))
				.sorted(Comparator.comparing(Notification::createdAt).reversed())
				.toList();
	}

	private static boolean overlaps(LocalTime from, LocalTime to, LocalTime otherFrom, LocalTime otherTo) {
		return from.isBefore(otherTo) && otherFrom.isBefore(to);
	}

	private static String name(RoomId room) {
		return room.building() + "-" + room.number();
	}

	private static String freedMessage(WaitlistEntry entry) {
		return "חדר %s התפנה ב-%s בשעות %s–%s. אפשר לשריין אותו עכשיו."
				.formatted(name(entry.roomId()), entry.date(), entry.from(), entry.to());
	}
}
