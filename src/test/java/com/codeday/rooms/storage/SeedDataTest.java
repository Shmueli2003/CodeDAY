package com.codeday.rooms.storage;

import java.nio.file.Path;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.domain.User;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** Reads the real seed files through the repositories, so a broken seed fails the build. */
class SeedDataTest {

	private final AppProperties seedAsData = new AppProperties(Path.of("data/seed"), Path.of("data/seed"), false);
	private final JsonMapper mapper = JsonConfig.mapper();

	@Test
	void usersIncludeStudentsAndAnAdmin() {
		var users = new UserRepository(seedAsData, mapper).findAll();

		assertThat(users).extracting(User::role).contains(Role.STUDENT, Role.ADMIN);
		assertThat(users).allSatisfy(u -> {
			assertThat(u.idNumber()).isNotBlank();
			assertThat(u.email()).contains("@");
			assertThat(u.firstName()).isNotBlank();
			assertThat(u.lastName()).isNotBlank();
		});
	}

	@Test
	void roomsWithTheSameNumberInDifferentBuildingsAreDifferentRooms() {
		var rooms = new RoomRepository(seedAsData, mapper).findAll();

		assertThat(rooms).extracting(r -> r.id()).doesNotHaveDuplicates()
				.contains(new RoomId(72, 101), new RoomId(35, 101));
		assertThat(rooms).allSatisfy(r -> assertThat(r.capacity()).isPositive());
	}

	@Test
	void availabilityWindowsAreForExistingRoomsAndStartBeforeTheyEnd() {
		var roomIds = new RoomRepository(seedAsData, mapper).findAll().stream().map(r -> r.id()).toList();
		var windows = new AvailabilityRepository(seedAsData, mapper).findAll();

		assertThat(windows).isNotEmpty().allSatisfy(w -> {
			assertThat(roomIds).contains(w.roomId());
			assertThat(w.from()).isBefore(w.to());
		});
	}

	@Test
	void bookingsWaitlistAndNotificationsParse() {
		assertThat(new BookingRepository(seedAsData, mapper).findAll()).isNotNull();
		assertThat(new WaitlistRepository(seedAsData, mapper).findAll()).isNotNull();
		assertThat(new NotificationRepository(seedAsData, mapper).findAll()).isNotNull();
	}
}
