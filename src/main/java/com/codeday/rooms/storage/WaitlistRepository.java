package com.codeday.rooms.storage;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.domain.WaitlistEntry;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stored in waitlist.json. */
@Repository
public class WaitlistRepository extends JsonRepository<WaitlistEntry> {

	public WaitlistRepository(AppProperties properties, JsonMapper mapper) {
		super(properties, mapper, "waitlist.json", WaitlistEntry.class);
	}
}
