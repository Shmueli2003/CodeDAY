package com.codeday.rooms.room;

import java.nio.file.Path;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Room;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.StorageLock;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoomServiceTest {

	@TempDir
	Path data;

	RoomRepository rooms;
	RoomService service;

	@BeforeEach
	void setUp() {
		rooms = new RoomRepository(new AppProperties(data, data, false), JsonConfig.mapper());
		service = new RoomService(rooms, new StorageLock());
	}

	@Test
	void addedRoomIsSaved() {
		Room room = service.addRoom(72, 101, 4);

		assertThat(room).isEqualTo(new Room(72, 101, 4));
		assertThat(rooms.findAll()).containsExactly(room);
	}

	@Test
	void sameNumberInAnotherBuildingIsAnotherRoom() {
		service.addRoom(72, 101, 4);
		service.addRoom(35, 101, 6);

		assertThat(rooms.findAll()).extracting(Room::id).containsExactlyInAnyOrder(new RoomId(72, 101), new RoomId(35, 101));
	}

	@Test
	void sameBuildingAndNumberIsADuplicateAndChangesNothing() {
		service.addRoom(72, 101, 4);

		assertError(() -> service.addRoom(72, 101, 10), ErrorCode.DUPLICATE);
		assertThat(rooms.findAll()).containsExactly(new Room(72, 101, 4));
	}

	@Test
	void buildingNumberAndCapacityMustBePositive() {
		assertError(() -> service.addRoom(0, 101, 4), ErrorCode.INVALID);
		assertError(() -> service.addRoom(72, -1, 4), ErrorCode.INVALID);
		assertError(() -> service.addRoom(72, 101, 0), ErrorCode.INVALID);
		assertThat(rooms.findAll()).isEmpty();
	}

	@Test
	void roomsAreListedByBuildingThenNumber() {
		service.addRoom(72, 102, 8);
		service.addRoom(35, 101, 6);
		service.addRoom(72, 101, 4);

		assertThat(service.listRooms()).extracting(Room::id)
				.containsExactly(new RoomId(35, 101), new RoomId(72, 101), new RoomId(72, 102));
	}

	@Test
	void findingAMissingRoomIsNotFound() {
		assertError(() -> service.getRoom(new RoomId(72, 101)), ErrorCode.NOT_FOUND);
	}

	@Test
	void aRoomCanHaveDetails() {
		Room m1 = new Room(1, 103, 10, "M1", "חדר ישיבות גדול", "ישיבות ופגישות מקוונות",
				"שולחן גדול וכיסאות", "מערכת סיסקו ספארק");

		Room room = service.addRoom(m1);

		assertThat(room).isEqualTo(m1);
		assertThat(rooms.findAll()).containsExactly(m1);
	}

	@Test
	void detailsAreTrimmedAndBlankDetailsAreLeftOut() {
		Room room = service.addRoom(new Room(1, 103, 10, "  M1 ", " ", "", "  שולחן  ", null));

		assertThat(room).isEqualTo(new Room(1, 103, 10, "M1", null, null, "שולחן", null));
	}

	@Test
	void aRoomWithoutDetailsIsStoredAsBefore() throws Exception {
		service.addRoom(72, 101, 4);

		assertThat(java.nio.file.Files.readString(data.resolve("rooms.json")))
				.doesNotContain("name").doesNotContain("usage").doesNotContain("null");
	}

	@Test
	void aNameLongerThanTwentyCharactersIsInvalid() {
		assertError(() -> service.addRoom(new Room(1, 103, 10, "M".repeat(21), null, null, null, null)),
				ErrorCode.INVALID);
		assertThat(rooms.findAll()).isEmpty();
	}

	@Test
	void aDetailLongerThanThreeHundredCharactersIsInvalid() {
		assertError(() -> service.addRoom(new Room(1, 103, 10, "M1", null, "x".repeat(301), null, null)),
				ErrorCode.INVALID);
		assertThat(rooms.findAll()).isEmpty();
	}

	static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call).isInstanceOf(AppException.class)
				.extracting(e -> ((AppException) e).code()).isEqualTo(code);
	}
}
