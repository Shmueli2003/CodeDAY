package com.codeday.rooms.booking;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Room;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.codeday.rooms.booking.BookingFixture.ADMIN;
import static com.codeday.rooms.booking.BookingFixture.DANA;
import static com.codeday.rooms.booking.BookingFixture.DAY;
import static com.codeday.rooms.booking.BookingFixture.YOSSI;
import static com.codeday.rooms.booking.BookingFixture.assertRejected;
import static com.codeday.rooms.booking.BookingFixture.t;
import static org.assertj.core.api.Assertions.assertThat;

class MyBookingsAndCancelTest {

	@TempDir
	Path data;

	BookingFixture fx;
	BookingService service;
	List<Object> events = new ArrayList<>();
	int nextId;

	@BeforeEach
	void room() {
		fx = new BookingFixture(data);
		fx.room(12, 102, 8);
		fx.open(12, 102, DAY, "08:00", "16:00");
		fx.open(12, 102, DAY.plusDays(1), "08:00", "16:00");
		service = new BookingService(fx.rooms, fx.availability, fx.bookings, fx.lock, fx.clock, events::add,
				() -> "b" + ++nextId);
	}

	@Test
	void listsOnlyMyBookingsSortedByDateAndTime() {
		var later = book(DANA, DAY.plusDays(1).toString(), "10:00", "12:00");
		var afternoon = book(DANA, DAY.toString(), "14:00", "15:00");
		var morning = book(DANA, DAY.toString(), "08:00", "09:00");
		book(YOSSI, DAY.toString(), "10:00", "12:00");

		assertThat(service.myBookings(DANA)).containsExactly(morning, afternoon, later);
		assertThat(service.myBookings(YOSSI)).hasSize(1);
	}

	@Test
	void studentWithoutBookingsGetsAnEmptyList() {
		assertThat(service.myBookings(YOSSI)).isEmpty();
	}

	@Test
	void adminHasNoBookingsToListOrCancel() {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");

		assertRejected(() -> service.myBookings(ADMIN), ErrorCode.FORBIDDEN);
		assertRejected(() -> service.cancel(ADMIN, booking.id()), ErrorCode.FORBIDDEN);
	}

	@Test
	void cancelMyBooking() {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");

		service.cancel(DANA, booking.id());

		var cancelled = withStatus(booking, BookingStatus.CANCELLED);
		assertThat(fx.bookings.findAll()).containsExactly(cancelled);
		assertThat(events).containsExactly(new BookingCancelled(cancelled));
	}

	@Test
	void listIncludesCancelledWithStatus() {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");
		service.cancel(DANA, booking.id());

		assertThat(service.myBookings(DANA)).extracting(Booking::status).containsExactly(BookingStatus.CANCELLED);
	}

	@Test
	void cannotCancelSomeoneElses() {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");

		assertRejected(() -> service.cancel(YOSSI, booking.id()), ErrorCode.FORBIDDEN);

		assertThat(fx.bookings.findAll()).containsExactly(booking);
		assertThat(events).isEmpty();
	}

	@Test
	void unknownBookingIsNotFound() {
		assertRejected(() -> service.cancel(DANA, "no-such-booking"), ErrorCode.NOT_FOUND);
		assertRejected(() -> service.cancel(DANA, null), ErrorCode.NOT_FOUND);
	}

	@Test
	void cancelTwiceIsAlreadyCancelled() {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");
		service.cancel(DANA, booking.id());

		assertRejected(() -> service.cancel(DANA, booking.id()), ErrorCode.ALREADY_CANCELLED);

		assertThat(events).hasSize(1);
	}

	@Test
	void rejectedCancelChangesNothing() throws Exception {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");
		var done = book(DANA, DAY.toString(), "13:00", "14:00");
		service.cancel(DANA, done.id());
		events.clear();
		var file = data.resolve("bookings.json");
		var before = Files.readAllBytes(file);

		assertRejected(() -> service.cancel(YOSSI, booking.id()), ErrorCode.FORBIDDEN);
		assertRejected(() -> service.cancel(DANA, "no-such-booking"), ErrorCode.NOT_FOUND);
		assertRejected(() -> service.cancel(DANA, done.id()), ErrorCode.ALREADY_CANCELLED);

		assertThat(Files.readAllBytes(file)).isEqualTo(before);
		assertThat(events).isEmpty();
	}

	@Test
	void cancelledBookingFreesTheSlot() {
		var booking = book(DANA, DAY.toString(), "10:00", "12:00");
		var search = new SearchService(fx.rooms, fx.availability, fx.bookings, fx.clock);
		assertThat(search.findFreeRooms(YOSSI, DAY, t("10:00"), t("12:00"), 2)).isEmpty();

		service.cancel(DANA, booking.id());

		assertThat(search.findFreeRooms(YOSSI, DAY, t("10:00"), t("12:00"), 2)).containsExactly(new Room(12, 102, 8));
		assertThat(book(YOSSI, DAY.toString(), "10:00", "12:00").status()).isEqualTo(BookingStatus.ACTIVE);
	}

	private Booking book(CurrentUser user, String date, String from, String to) {
		return service.book(user, new BookingRequest(12, 102, LocalDate.parse(date), t(from), t(to), 2));
	}

	private static Booking withStatus(Booking b, BookingStatus status) {
		return new Booking(b.id(), b.userId(), b.building(), b.number(), b.date(), b.from(), b.to(), b.participants(),
				status);
	}
}
