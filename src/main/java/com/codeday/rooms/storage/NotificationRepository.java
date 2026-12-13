package com.codeday.rooms.storage;

import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.domain.Notification;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Stored in notifications.json. */
@Repository
public class NotificationRepository extends JsonRepository<Notification> {

	public NotificationRepository(AppProperties properties, JsonMapper mapper) {
		super(properties, mapper, "notifications.json", Notification.class);
	}
}
