package com.codeday.rooms.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A room, identified by building and number together. Its name (such as M1),
 * type, use, furniture and technology are optional: a room without them is
 * stored and sent without those fields, as before they existed.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Room(int building, int number, int capacity,
		String name, String title, String usage, String furniture, String technology) {

	/** A room with no details beyond its size. */
	public Room(int building, int number, int capacity) {
		this(building, number, capacity, null, null, null, null, null);
	}

	public RoomId id() {
		return new RoomId(building, number);
	}
}
