package com.codeday.rooms.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.domain.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * The demo data in data/demo: the rooms of the eXlab, the innovation space in the
 * Sapir College library building, as the college's page describes them.
 */
class DemoDataTest {

	private static final Path DEMO = Path.of("data/demo");
	private static final Path SEED = Path.of("data/seed");

	private final AppProperties demo = new AppProperties(DEMO, DEMO, false);

	@Test
	void theDemoHasTheSevenBookableSpacesOfTheEXlabWithTheirChairs() {
		List<Room> rooms = new RoomRepository(demo, JsonConfig.mapper()).findAll();

		assertThat(rooms).extracting(Room::name, Room::capacity).containsExactly(
				tuple("GR", 15), tuple("W1", 20), tuple("M1", 10), tuple("M2", 6),
				tuple("CS1–CS10", 10), tuple("W2–W3", 8), tuple("W4", 8));
	}

	@Test
	void everyDemoRoomHasAllItsDetails() {
		for (Room room : new RoomRepository(demo, JsonConfig.mapper()).findAll()) {
			assertThat(List.of(room.title(), room.usage(), room.furniture(), room.technology()))
					.as(room.name()).allSatisfy(detail -> assertThat(detail).isNotBlank());
		}
	}

	@Test
	void everyDemoWindowIsOfADemoRoomAndNoneOverlap() {
		List<Room> rooms = new RoomRepository(demo, JsonConfig.mapper()).findAll();
		List<Availability> windows = new AvailabilityRepository(demo, JsonConfig.mapper()).findAll();

		assertThat(windows).isNotEmpty();
		for (Availability window : windows) {
			assertThat(rooms).anyMatch(room -> room.building() == window.building() && room.number() == window.number());
			assertThat(window.from()).isBefore(window.to());
		}
		List<Availability> sorted = windows.stream()
				.sorted(Comparator.comparingInt(Availability::building).thenComparingInt(Availability::number)
						.thenComparing(Availability::date).thenComparing(Availability::from))
				.toList();
		for (int i = 1; i < sorted.size(); i++) {
			Availability before = sorted.get(i - 1);
			Availability after = sorted.get(i);
			if (before.building() == after.building() && before.number() == after.number()
					&& before.date().equals(after.date())) {
				assertThat(before.to()).as("windows are stored merged").isBefore(after.from());
			}
		}
	}

	@Test
	void everyDemoBookingIsAStudentsAndFitsItsRoomAndAnOpenWindow() {
		List<Room> rooms = new RoomRepository(demo, JsonConfig.mapper()).findAll();
		List<Availability> windows = new AvailabilityRepository(demo, JsonConfig.mapper()).findAll();
		List<User> users = new UserRepository(demo, JsonConfig.mapper()).findAll();
		List<Booking> bookings = new BookingRepository(demo, JsonConfig.mapper()).findAll();

		assertThat(bookings).isNotEmpty();
		for (Booking booking : bookings) {
			assertThat(booking.status()).isEqualTo(BookingStatus.ACTIVE);
			assertThat(users).anyMatch(user -> user.idNumber().equals(booking.userId()) && user.role() == Role.STUDENT);
			Room room = rooms.stream().filter(r -> r.id().equals(booking.roomId())).findFirst().orElseThrow();
			assertThat(booking.participants()).isBetween(1, room.capacity());
			assertThat(windows).as(booking.id()).anyMatch(w -> w.building() == booking.building()
					&& w.number() == booking.number() && w.date().equals(booking.date())
					&& !w.from().isAfter(booking.from()) && !w.to().isBefore(booking.to()));
			assertThat(bookings).filteredOn(other -> other != booking && other.roomId().equals(booking.roomId())
					&& other.date().equals(booking.date())
					&& other.from().isBefore(booking.to()) && booking.from().isBefore(other.to()))
					.as("overlaps " + booking.id()).isEmpty();
		}
	}

	/**
	 * The bookings are there to show a taken room and the waitlist, and both only
	 * work for a time still ahead. In the last week of the opening hours, they stay
	 * ahead for as long as the demo can be booked at all.
	 */
	@Test
	void everyDemoBookingIsInTheLastWeekOfTheOpeningHours() {
		List<Availability> windows = new AvailabilityRepository(demo, JsonConfig.mapper()).findAll();
		List<Booking> bookings = new BookingRepository(demo, JsonConfig.mapper()).findAll();
		LocalDate last = windows.stream().map(Availability::date).max(Comparator.naturalOrder()).orElseThrow();

		assertThat(bookings).isNotEmpty();
		for (Booking booking : bookings) {
			assertThat(booking.date()).as(booking.id()).isAfter(last.minusWeeks(1)).isBeforeOrEqualTo(last);
		}
	}

	@Test
	void theDemoHasEverySeedFileAndTheSameAccounts() throws IOException {
		try (Stream<Path> files = Files.list(SEED)) {
			for (Path file : files.toList()) {
				assertThat(DEMO.resolve(file.getFileName())).as(file.getFileName().toString()).exists();
			}
		}
		assertThat(Files.readString(DEMO.resolve("users.json"))).isEqualTo(Files.readString(SEED.resolve("users.json")));
	}
}
