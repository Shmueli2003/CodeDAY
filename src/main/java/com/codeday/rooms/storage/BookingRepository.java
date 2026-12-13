package com.codeday.rooms.storage;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.domain.Booking;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stored in bookings.json. */
@Repository
public class BookingRepository extends JsonRepository<Booking> {

	public BookingRepository(AppProperties properties, JsonMapper mapper) {
		super(properties, mapper, "bookings.json", Booking.class);
	}
}
