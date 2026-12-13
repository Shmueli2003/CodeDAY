package com.codeday.rooms.booking;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;

import com.codeday.rooms.auth.CurrentUser;
import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.ClockConfig;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.BookingRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.StorageLock;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real repositories in a temporary folder, and a clock frozen at 2026-12-14 08:00 Israel time. */
final class BookingFixture {

	static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
	static final LocalDate DAY = TODAY.plusDays(1);
	static final CurrentUser DANA = new CurrentUser("111111118", Role.STUDENT);
	static final CurrentUser YOSSI = new CurrentUser("222222226", Role.STUDENT);
	static final CurrentUser ADMIN = new CurrentUser("333333334", Role.ADMIN);

	final Clock clock = Clock.fixed(LocalDateTime.of(TODAY, LocalTime.of(8, 0)).atZone(ClockConfig.ZONE).toInstant(),
			ClockConfig.ZONE);
	final RoomRepository rooms;
	final AvailabilityRepository availability;
	final BookingRepository bookings;
	final StorageLock lock = new StorageLock();

	BookingFixture(Path dataDir) {
		var properties = new AppProperties(dataDir, dataDir, false);
		var mapper = JsonConfig.mapper();
		rooms = new RoomRepository(properties, mapper);
		availability = new AvailabilityRepository(properties, mapper);
		bookings = new BookingRepository(properties, mapper);
	}

	void room(int building, int number, int capacity) {
		var all = new ArrayList<>(rooms.findAll());
		all.add(new Room(building, number, capacity));
		rooms.saveAll(all);
	}

	void open(int building, int number, LocalDate date, String from, String to) {
		var all = new ArrayList<>(availability.findAll());
		all.add(new Availability(building, number, date, t(from), t(to)));
		availability.saveAll(all);
	}

	Booking booking(String id, CurrentUser user, int building, int number, LocalDate date, String from, String to,
			BookingStatus status) {
		var booking = new Booking(id, user.idNumber(), building, number, date, t(from), t(to), 2, status);
		var all = new ArrayList<>(bookings.findAll());
		all.add(booking);
		bookings.saveAll(all);
		return booking;
	}

	static LocalTime t(String time) {
		return LocalTime.parse(time);
	}

	static void assertRejected(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
				e -> assertThat(e.code()).as(e.getMessage()).isEqualTo(code));
	}
}
