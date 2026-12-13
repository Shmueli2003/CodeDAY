package com.codeday.rooms.availability;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.ClockConfig;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Availability;
import com.codeday.rooms.domain.RoomId;
import com.codeday.rooms.room.RoomService;
import com.codeday.rooms.storage.AvailabilityRepository;
import com.codeday.rooms.storage.RoomRepository;
import com.codeday.rooms.storage.StorageLock;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityServiceTest {

	static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
	static final LocalDate DAY = LocalDate.of(2026, 12, 20);
	static final RoomId ROOM = new RoomId(72, 101);

	@TempDir
	Path data;

	AvailabilityRepository windows;
	AvailabilityService service;

	@BeforeEach
	void setUp() {
		var properties = new AppProperties(data, data, false, LocalDateTime.of(TODAY, LocalTime.of(8, 0)));
		var mapper = JsonConfig.mapper();
		var lock = new StorageLock();
		var rooms = new RoomService(new RoomRepository(properties, mapper), lock);
		rooms.addRoom(72, 101, 4);
		rooms.addRoom(35, 101, 6);
		windows = new AvailabilityRepository(properties, mapper);
		Clock clock = new ClockConfig().clock(properties);
		service = new AvailabilityService(rooms, windows, lock, clock);
	}

	private static LocalTime t(int hour) {
		return LocalTime.of(hour, 0);
	}

	@Test
	void windowIsSavedForTheRoom() {
		Availability window = service.addWindow(ROOM, DAY, t(8), t(12));

		assertThat(window).isEqualTo(new Availability(72, 101, DAY, t(8), t(12)));
		assertThat(windows.findAll()).containsExactly(window);
	}

	@Test
	void todayIsAllowed() {
		assertThat(service.addWindow(ROOM, TODAY, t(10), t(12)).date()).isEqualTo(TODAY);
	}

	@Test
	void overlappingWindowsOfTheSameRoomAndDayAreMerged() {
		service.addWindow(ROOM, DAY, t(8), t(12));

		Availability merged = service.addWindow(ROOM, DAY, t(10), t(14));

		assertThat(merged).isEqualTo(new Availability(72, 101, DAY, t(8), t(14)));
		assertThat(windows.findAll()).containsExactly(merged);
	}

	@Test
	void touchingWindowsAreMerged() {
		service.addWindow(ROOM, DAY, t(8), t(10));
		service.addWindow(ROOM, DAY, t(12), t(14));

		service.addWindow(ROOM, DAY, t(10), t(12));

		assertThat(windows.findAll()).containsExactly(new Availability(72, 101, DAY, t(8), t(14)));
	}

	@Test
	void separateWindowsOtherDaysAndOtherRoomsStayApart() {
		service.addWindow(ROOM, DAY, t(8), t(10));
		service.addWindow(ROOM, DAY, t(12), t(14));
		service.addWindow(ROOM, DAY.plusDays(1), t(8), t(10));
		service.addWindow(new RoomId(35, 101), DAY, t(8), t(10));

		assertThat(windows.findAll()).hasSize(4);
	}

	@Test
	void unknownRoomIsNotFound() {
		assertError(() -> service.addWindow(new RoomId(99, 1), DAY, t(8), t(10)), ErrorCode.NOT_FOUND);
	}

	@Test
	void startMustBeBeforeEnd() {
		assertError(() -> service.addWindow(ROOM, DAY, t(12), t(12)), ErrorCode.INVALID);
		assertError(() -> service.addWindow(ROOM, DAY, t(14), t(12)), ErrorCode.INVALID);
	}

	@Test
	void pastDateIsInvalid() {
		assertError(() -> service.addWindow(ROOM, TODAY.minusDays(1), t(8), t(10)), ErrorCode.INVALID);
	}

	@Test
	void missingValuesAreInvalid() {
		assertError(() -> service.addWindow(ROOM, null, t(8), t(10)), ErrorCode.INVALID);
		assertError(() -> service.addWindow(ROOM, DAY, null, t(10)), ErrorCode.INVALID);
		assertError(() -> service.addWindow(ROOM, DAY, t(8), null), ErrorCode.INVALID);
		assertThat(windows.findAll()).isEmpty();
	}

	@Test
	void windowsOfARoomAreListedByDateAndTime() {
		service.addWindow(ROOM, DAY.plusDays(1), t(8), t(10));
		service.addWindow(ROOM, DAY, t(14), t(16));
		service.addWindow(ROOM, DAY, t(8), t(10));
		service.addWindow(new RoomId(35, 101), DAY, t(8), t(10));

		assertThat(service.windowsFor(ROOM)).containsExactly(
				new Availability(72, 101, DAY, t(8), t(10)),
				new Availability(72, 101, DAY, t(14), t(16)),
				new Availability(72, 101, DAY.plusDays(1), t(8), t(10)));
	}

	static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call).isInstanceOf(AppException.class)
				.extracting(e -> ((AppException) e).code()).isEqualTo(code);
	}
}
