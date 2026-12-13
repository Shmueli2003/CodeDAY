package com.codeday.rooms.domain;

public record Room(int building, int number, int capacity) {

	public RoomId id() {
		return new RoomId(building, number);
	}
}
