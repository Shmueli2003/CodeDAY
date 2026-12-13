package com.codeday.rooms.booking;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.codeday.rooms.booking.BookingFixture.ADMIN;
import static com.codeday.rooms.booking.BookingFixture.DANA;
import static com.codeday.rooms.booking.BookingFixture.DAY;
import static com.codeday.rooms.booking.BookingFixture.TODAY;
import static com.codeday.rooms.booking.BookingFixture.YOSSI;
import static com.codeday.rooms.booking.BookingFixture.assertRejected;
import static com.codeday.rooms.booking.BookingFixture.t;
import static org.assertj.core.api.Assertions.assertThat;

class BookServiceTest {

	@TempDir
	Path data;

	BookingFixture fx;
	BookingService service;
	AtomicInteger nextId = new AtomicInteger();

	@BeforeEach
	void rooms() {
		fx = new BookingFixture(data);
		fx.room(12, 101, 4);
		fx.room(12, 102, 8);
		fx.open(12, 101, DAY, "08:00", "16:00");
		fx.open(12, 102, DAY, "08:00", "16:00");
		service = new BookingService(fx.rooms, fx.availability, fx.bookings, fx.lock, fx.clock, event -> {
		}, () -> "b" + nextId.incrementAndGet());
	}

	@Test
	void studentBooksAFreeRoom() {
		var booking = service.book(DANA, request(12, 102, DAY, "10:00", "12:00", 5));

		var expected = new Booking("b1", "111111118", 12, 102, DAY, t("10:00"), t("12:00"), 5, BookingStatus.ACTIVE);
		assertThat(booking).isEqualTo(expected);
		assertThat(fx.bookings.findAll()).containsExactly(expected);
	}

	@Test
	void bookingSurvivesRestart() {
		var booking = service.book(DANA, request(12, 102, DAY, "10:00", "12:00", 5));

		assertThat(new BookingFixture(data).bookings.findAll()).containsExactly(booking);
	}

	@Test
	void adminCannotBook() {
		assertRejected(() -> service.book(ADMIN, request(12, 102, DAY, "10:00", "12:00", 2)), ErrorCode.FORBIDDEN);
	}

	@Test
	void invalidRequests() {
		assertRejected(() -> book(12, 102, DAY, "10:00", "12:00", 0), ErrorCode.INVALID);
		assertRejected(() -> book(12, 102, DAY, "12:00", "10:00", 2), ErrorCode.INVALID);
		assertRejected(() -> book(12, 102, null, "10:00", "12:00", 2), ErrorCode.INVALID);
		assertRejected(() -> service.book(DANA, null), ErrorCode.INVALID);
	}

	@Test
	void bookingThatStartedAlreadyIsInvalid() {
		assertRejected(() -> book(12, 102, TODAY, "07:00", "09:00", 2), ErrorCode.INVALID);
		assertRejected(() -> book(12, 102, TODAY.minusDays(1), "10:00", "12:00", 2), ErrorCode.INVALID);
	}

	@Test
	void unknownRoomIsNotFound() {
		assertRejected(() -> book(99, 1, DAY, "10:00", "12:00", 2), ErrorCode.NOT_FOUND);
		assertRejected(() -> book(34, 101, DAY, "10:00", "12:00", 2), ErrorCode.NOT_FOUND);
	}

	@Test
	void tooManyParticipants() {
		assertRejected(() -> book(12, 101, DAY, "10:00", "12:00", 5), ErrorCode.CAPACITY);

		assertThat(book(12, 101, DAY, "10:00", "12:00", 4).participants()).isEqualTo(4);
	}

	@Test
	void outsideAvailabilityIsNotAvailable() {
		assertRejected(() -> book(12, 102, DAY, "15:00", "17:00", 2), ErrorCode.NOT_AVAILABLE);
		assertRejected(() -> book(12, 102, DAY.plusDays(1), "10:00", "12:00", 2), ErrorCode.NOT_AVAILABLE);
	}

	@Test
	void roomWithTouchingWindowsCanBeBookedAcrossTheSeam() {
		fx.open(12, 102, DAY.plusDays(1), "08:00", "12:00");
		fx.open(12, 102, DAY.plusDays(1), "12:00", "16:00");

		assertThat(book(12, 102, DAY.plusDays(1), "11:00", "13:00", 2).status()).isEqualTo(BookingStatus.ACTIVE);
	}

	@Test
	void overlapWithActiveBooking() {
		fx.booking("b0", YOSSI, 12, 102, DAY, "10:00", "12:00", BookingStatus.ACTIVE);

		assertRejected(() -> book(12, 102, DAY, "11:00", "13:00", 2), ErrorCode.OVERLAP);
		assertThat(book(12, 102, DAY, "12:00", "14:00", 2).status()).isEqualTo(BookingStatus.ACTIVE);
	}

	@Test
	void cancelledBookingDoesNotBlock() {
		fx.booking("b0", YOSSI, 12, 102, DAY, "10:00", "12:00", BookingStatus.CANCELLED);

		assertThat(book(12, 102, DAY, "10:00", "12:00", 2).status()).isEqualTo(BookingStatus.ACTIVE);
	}

	@Test
	void checkOrderWhenSeveralThingsAreWrong() {
		fx.booking("b0", YOSSI, 12, 102, DAY, "10:00", "12:00", BookingStatus.ACTIVE);

		assertRejected(() -> service.book(ADMIN, request(12, 102, DAY, "10:00", "12:00", 0)), ErrorCode.FORBIDDEN);
		assertRejected(() -> book(99, 1, DAY, "10:00", "12:00", 0), ErrorCode.INVALID);
		assertRejected(() -> book(99, 1, DAY, "10:00", "12:00", 99), ErrorCode.NOT_FOUND);
		assertRejected(() -> book(12, 101, DAY, "15:00", "17:00", 5), ErrorCode.CAPACITY);
		assertRejected(() -> book(12, 102, DAY, "11:00", "17:00", 2), ErrorCode.NOT_AVAILABLE);
	}

	@Test
	void rejectedBookingChangesNothing() throws Exception {
		fx.booking("b0", YOSSI, 12, 102, DAY, "10:00", "12:00", BookingStatus.ACTIVE);
		var file = data.resolve("bookings.json");
		var before = Files.readAllBytes(file);

		assertRejected(() -> service.book(ADMIN, request(12, 102, DAY, "13:00", "14:00", 2)), ErrorCode.FORBIDDEN);
		assertRejected(() -> book(12, 102, DAY, "13:00", "14:00", 0), ErrorCode.INVALID);
		assertRejected(() -> book(99, 1, DAY, "13:00", "14:00", 2), ErrorCode.NOT_FOUND);
		assertRejected(() -> book(12, 101, DAY, "13:00", "14:00", 5), ErrorCode.CAPACITY);
		assertRejected(() -> book(12, 102, DAY, "15:00", "17:00", 2), ErrorCode.NOT_AVAILABLE);
		assertRejected(() -> book(12, 102, DAY, "11:00", "13:00", 2), ErrorCode.OVERLAP);

		assertThat(Files.readAllBytes(file)).isEqualTo(before);
	}

	@Test
	void concurrentBookingsOfSameSlotLetExactlyOneThrough() throws Exception {
		int students = 20;
		var start = new CountDownLatch(1);
		var pool = Executors.newFixedThreadPool(students);
		var results = new ArrayList<Future<ErrorCode>>();
		for (int i = 0; i < students; i++) {
			var student = new CurrentUser(String.valueOf(400000000 + i), Role.STUDENT);
			results.add(pool.submit(() -> {
				start.await();
				try {
					service.book(student, request(12, 102, DAY, "10:00", "12:00", 2));
					return null;
				}
				catch (AppException e) {
					return e.code();
				}
			}));
		}
		start.countDown();
		pool.shutdown();
		assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

		var outcomes = new ArrayList<ErrorCode>();
		for (var result : results) {
			outcomes.add(result.get());
		}
		assertThat(outcomes).filteredOn(code -> code == null).hasSize(1);
		assertThat(outcomes).filteredOn(code -> code != null).hasSize(students - 1).containsOnly(ErrorCode.OVERLAP);
		assertThat(fx.bookings.findAll()).filteredOn(b -> b.status() == BookingStatus.ACTIVE).hasSize(1);
	}

	private Booking book(int building, int number, LocalDate date, String from, String to, int participants) {
		return service.book(DANA, request(building, number, date, from, to, participants));
	}

	private static BookingRequest request(int building, int number, LocalDate date, String from, String to,
			int participants) {
		return new BookingRequest(building, number, date, from == null ? null : t(from), to == null ? null : t(to),
				participants);
	}
}
