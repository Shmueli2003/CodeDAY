package com.codeday.rooms.storage;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.domain.Availability;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stored in availability.json. */
@Repository
public class AvailabilityRepository extends JsonRepository<Availability> {

	public AvailabilityRepository(AppProperties properties, JsonMapper mapper) {
		super(properties, mapper, "availability.json", Availability.class);
	}
}
