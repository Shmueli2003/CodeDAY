package com.codeday.rooms.domain;

import java.time.Instant;

/** A message kept inside the system, for example "the room you waited for is free". */
public record Notification(String id, String userId, String message, Instant createdAt, boolean read) {
}
