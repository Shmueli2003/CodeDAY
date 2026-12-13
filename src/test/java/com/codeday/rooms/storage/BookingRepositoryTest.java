package com.codeday.rooms.storage;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Booking;
import com.codeday.rooms.domain.BookingStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class BookingRepositoryTest {

	@TempDir
	Path data;

	@Test
	void savedBookingsAreReadBackFromBookingsJson() {
		var repository = new BookingRepository(new AppProperties(data, data, false), JsonConfig.mapper());
		var booking = new Booking("b-1", "111111118", 72, 101, LocalDate.of(2027, 1, 10),
				LocalTime.of(10, 0), LocalTime.of(12, 0), 3, BookingStatus.ACTIVE);

		repository.saveAll(List.of(booking));

		assertThat(data.resolve("bookings.json")).exists();
		assertThat(repository.findAll()).containsExactly(booking);
	}
}
