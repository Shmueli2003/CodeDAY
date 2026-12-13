package com.codeday.rooms.booking;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Room;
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
import static org.assertj.core.api.Assertions.assertThatCode;

class SearchServiceTest {

	@TempDir
	Path data;

	BookingFixture fx;
	SearchService search;

	@BeforeEach
	void rooms() {
		fx = new BookingFixture(data);
		fx.room(12, 101, 4);
		fx.room(12, 102, 8);
		fx.room(34, 101, 6);
		fx.open(12, 101, DAY, "08:00", "16:00");
		fx.open(12, 102, DAY, "08:00", "16:00");
		fx.open(34, 101, DAY, "08:00", "16:00");
		search = new SearchService(fx.rooms, fx.availability, fx.bookings, fx.clock);
	}

	@Test
	void findsRoomsOpenAndBigEnough() {
		assertThat(find(DAY, "10:00", "12:00", 5)).containsExactly(new Room(12, 102, 8), new Room(34, 101, 6));
	}

	@Test
	void sameRoomNumberInAnotherBuildingIsAnotherRoom() {
		fx.booking("b1", YOSSI, 12, 101, DAY, "10:00", "12:00", BookingStatus.ACTIVE);

		assertThat(find(DAY, "10:00", "12:00", 2)).containsExactly(new Room(12, 102, 8), new Room(34, 101, 6));
	}

	@Test
	void activeOverlappingBookingHidesRoom() {
		fx.booking("b1", YOSSI, 12, 102, DAY, "11:00", "13:00", BookingStatus.ACTIVE);

		assertThat(find(DAY, "10:00", "12:00", 2)).doesNotContain(new Room(12, 102, 8));
	}

	@Test
	void touchingBookingDoesNotHideRoom() {
		fx.booking("b1", YOSSI, 12, 102, DAY, "08:00", "10:00", BookingStatus.ACTIVE);

		assertThat(find(DAY, "10:00", "12:00", 2)).contains(new Room(12, 102, 8));
	}

	@Test
	void cancelledBookingDoesNotHideRoom() {
		fx.booking("b1", YOSSI, 12, 102, DAY, "10:00", "12:00", BookingStatus.CANCELLED);

		assertThat(find(DAY, "10:00", "12:00", 2)).contains(new Room(12, 102, 8));
	}

	@Test
	void bookingOnAnotherDateDoesNotHideRoom() {
		fx.booking("b1", YOSSI, 12, 102, DAY.plusDays(1), "10:00", "12:00", BookingStatus.ACTIVE);

		assertThat(find(DAY, "10:00", "12:00", 2)).contains(new Room(12, 102, 8));
	}

	@Test
	void roomOutsideAvailabilityIsNotListed() {
		assertThat(find(DAY, "15:00", "17:00", 2)).isEmpty();
		assertThat(find(DAY.plusDays(1), "10:00", "12:00", 2)).isEmpty();
	}

	@Test
	void roomWithTouchingWindowsIsFreeAcrossTheSeam() {
		fx.room(40, 1, 4);
		fx.open(40, 1, DAY.plusDays(1), "08:00", "12:00");
		fx.open(40, 1, DAY.plusDays(1), "12:00", "16:00");

		assertThat(find(DAY.plusDays(1), "11:00", "13:00", 2)).containsExactly(new Room(40, 1, 4));
	}

	@Test
	void resultIsSortedByBuildingThenNumber() {
		fx.room(5, 300, 10);
		fx.room(5, 20, 10);
		fx.open(5, 300, DAY, "08:00", "16:00");
		fx.open(5, 20, DAY, "08:00", "16:00");

		assertThat(find(DAY, "10:00", "12:00", 1)).containsExactly(
				new Room(5, 20, 10), new Room(5, 300, 10), new Room(12, 101, 4), new Room(12, 102, 8),
				new Room(34, 101, 6));
	}

	@Test
	void adminCannotSearch() {
		assertRejected(() -> search.findFreeRooms(ADMIN, DAY, t("10:00"), t("12:00"), 2), ErrorCode.FORBIDDEN);
	}

	@Test
	void invalidSearchIsRejected() {
		assertRejected(() -> find(DAY, "10:00", "12:00", 0), ErrorCode.INVALID);
		assertRejected(() -> find(DAY, "12:00", "10:00", 2), ErrorCode.INVALID);
		assertRejected(() -> find(DAY, "10:00", "10:00", 2), ErrorCode.INVALID);
		assertRejected(() -> search.findFreeRooms(DANA, null, t("10:00"), t("12:00"), 2), ErrorCode.INVALID);
		assertRejected(() -> search.findFreeRooms(DANA, DAY, null, t("12:00"), 2), ErrorCode.INVALID);
	}

	@Test
	void searchInThePastIsInvalid() {
		assertRejected(() -> find(TODAY.minusDays(1), "10:00", "12:00", 2), ErrorCode.INVALID);
		assertRejected(() -> find(TODAY, "07:00", "09:00", 2), ErrorCode.INVALID);
		assertThatCode(() -> find(TODAY, "08:00", "09:00", 2)).doesNotThrowAnyException();
	}

	private List<Room> find(LocalDate date, String from, String to, int participants) {
		return search.findFreeRooms(DANA, date, t(from), t(to), participants);
	}
}
