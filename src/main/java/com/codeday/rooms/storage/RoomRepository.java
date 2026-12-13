package com.codeday.rooms.storage;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.domain.Room;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stored in rooms.json. */
@Repository
public class RoomRepository extends JsonRepository<Room> {

	public RoomRepository(AppProperties properties, JsonMapper mapper) {
		super(properties, mapper, "rooms.json", Room.class);
	}
}
