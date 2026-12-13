package com.codeday.rooms.storage;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.domain.User;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stored in users.json. */
@Repository
public class UserRepository extends JsonRepository<User> {

	public UserRepository(AppProperties properties, JsonMapper mapper) {
		super(properties, mapper, "users.json", User.class);
	}
}
