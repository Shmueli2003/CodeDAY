package com.codeday.rooms.domain;

/** A registered student or administrator. Identified by ID number and email together. */
public record User(String idNumber, String firstName, String lastName, String email, Role role) {
}
