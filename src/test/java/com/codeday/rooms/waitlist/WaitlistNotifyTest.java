package com.codeday.rooms.waitlist;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.codeday.rooms.booking.BookingCancelled;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.WaitlistEntry;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.DataResetService;
import com.codeday.rooms.storage.NotificationRepository;
import com.codeday.rooms.storage.StorageLock;
import com.codeday.rooms.storage.WaitlistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Story 4: when a booking is cancelled (story 3 publishes {@link BookingCancelled} inside its
 * storage transaction), every student waiting for that room, day and a time that is now
 * completely free gets a notification and leaves the waitlist.
 */
@SpringBootTest(properties = { "app.data-dir=target/test-data/waitlist-notify", "app.fixed-time=2026-12-14T08:00" })
class WaitlistNotifyTest {

	private static final LocalDate DAY = LocalDate.of(2027, 1, 10);
	private static final String DANA = "111111118";
	private static final String YOSSI = "222222226";
	private static final String OWNER = "999999998";

	@Autowired
	ApplicationEventPublisher events;

	@Autowired
	StorageLock lock;

	@Autowired
	DataResetService reset;

	@Autowired
	BookingRepository bookings;

	@Autowired
	WaitlistRepository waitlist;

	@Autowired
	NotificationRepository notifications;

	@BeforeEach
	void startFromSeed() {
		reset.reset();
	}

	private static Booking booking(String id, int from, int to, BookingStatus status) {
		return new Booking(id, OWNER, 72, 101, DAY, LocalTime.of(from, 0), LocalTime.of(to, 0), 3, status);
	}

	private static WaitlistEntry waiting(String id, String userId, int building, int number, LocalDate date,
			int from, int to) {
		return new WaitlistEntry(id, userId, building, number, date, LocalTime.of(from, 0), LocalTime.of(to, 0),
				Instant.parse("2026-12-14T06:00:00Z"));
	}

	/** The way story 3 cancels: save the cancelled booking, then publish, all in one transaction. */
	private void cancel(Booking cancelled) {
		lock.run(() -> {
			List<Booking> all = new ArrayList<>(bookings.findAll());
			all.removeIf(b -> b.id().equals(cancelled.id()));
			all.add(cancelled);
			bookings.saveAll(all);
			events.publishEvent(new BookingCancelled(cancelled));
		});
	}

	@Test
	void theWaitingStudentIsToldAndLeavesTheWaitlist() {
		bookings.saveAll(List.of(booking("b-1", 10, 12, BookingStatus.ACTIVE)));
		waitlist.saveAll(List.of(waiting("w-dana", DANA, 72, 101, DAY, 10, 12)));

		cancel(booking("b-1", 10, 12, BookingStatus.CANCELLED));

		assertThat(notifications.findAll()).singleElement().satisfies(n -> {
			assertThat(n.id()).isNotBlank();
			assertThat(n.userId()).isEqualTo(DANA);
			assertThat(n.message()).contains("72-101", "2027-01-10", "10:00", "12:00");
			assertThat(n.read()).isFalse();
			assertThat(n.createdAt()).isEqualTo(Instant.parse("2026-12-14T06:00:00Z"));
		});
		assertThat(waitlist.findAll()).isEmpty();
	}

	@Test
	void everyoneWaitingForAnOverlappingTimeIsTold() {
		bookings.saveAll(List.of(booking("b-1", 10, 12, BookingStatus.ACTIVE)));
		waitlist.saveAll(List.of(
				waiting("w-dana", DANA, 72, 101, DAY, 10, 12),
				waiting("w-yossi", YOSSI, 72, 101, DAY, 11, 12)));

		cancel(booking("b-1", 10, 12, BookingStatus.CANCELLED));

		assertThat(notifications.findAll()).extracting(n -> n.userId()).containsExactlyInAnyOrder(DANA, YOSSI);
		assertThat(waitlist.findAll()).isEmpty();
	}

	@Test
	void studentsWaitingForAnotherRoomDayOrTimeKeepWaiting() {
		bookings.saveAll(List.of(booking("b-1", 10, 12, BookingStatus.ACTIVE)));
		List<WaitlistEntry> others = List.of(
				waiting("w-room", DANA, 72, 102, DAY, 10, 12),
				waiting("w-day", DANA, 72, 101, DAY.plusDays(1), 10, 12),
				waiting("w-after", YOSSI, 72, 101, DAY, 12, 14));
		waitlist.saveAll(others);

		cancel(booking("b-1", 10, 12, BookingStatus.CANCELLED));

		assertThat(notifications.findAll()).isEmpty();
		assertThat(waitlist.findAll()).containsExactlyInAnyOrderElementsOf(others);
	}

	@Test
	void aStudentWhoseTimeIsStillPartlyBookedKeepsWaiting() {
		bookings.saveAll(List.of(
				booking("b-1", 10, 12, BookingStatus.ACTIVE),
				booking("b-2", 12, 14, BookingStatus.ACTIVE)));
		waitlist.saveAll(List.of(waiting("w-dana", DANA, 72, 101, DAY, 10, 14)));

		cancel(booking("b-1", 10, 12, BookingStatus.CANCELLED));

		assertThat(notifications.findAll()).isEmpty();
		assertThat(waitlist.findAll()).hasSize(1);
	}

	@Test
	void theCancelledBookingDoesNotCountEvenIfStillSavedAsActive() {
		bookings.saveAll(List.of(booking("b-1", 10, 12, BookingStatus.ACTIVE)));
		waitlist.saveAll(List.of(waiting("w-dana", DANA, 72, 101, DAY, 10, 12)));

		lock.run(() -> events.publishEvent(new BookingCancelled(booking("b-1", 10, 12, BookingStatus.CANCELLED))));

		assertThat(notifications.findAll()).hasSize(1);
		assertThat(waitlist.findAll()).isEmpty();
	}

	@Test
	void aCancelWithNobodyWaitingChangesNothing() {
		bookings.saveAll(List.of(booking("b-1", 10, 12, BookingStatus.ACTIVE)));

		cancel(booking("b-1", 10, 12, BookingStatus.CANCELLED));

		assertThat(notifications.findAll()).isEmpty();
		assertThat(waitlist.findAll()).isEmpty();
	}
}
