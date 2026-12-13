package com.codeday.rooms.domain;

/** A room is identified by building number and room number together. */
public record RoomId(int building, int number) {
}
