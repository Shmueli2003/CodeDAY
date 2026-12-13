package com.codeday.rooms.auth;

import java.util.Locale;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.User;
import com.codeday.rooms.storage.UserRepository;
import org.springframework.stereotype.Service;

/**
 * Identifies a user by ID number and email together. There are no passwords.
 * The email is compared ignoring case; surrounding spaces are ignored.
 */
@Service
public class AuthService {

	private final UserRepository users;

	public AuthService(UserRepository users) {
		this.users = users;
	}

	public User authenticate(String idNumber, String email) {
		String id = normalize(idNumber);
		String mail = normalize(email);
		if (id.isEmpty() || mail.isEmpty()) {
			throw unauthenticated();
		}
		return users.findAll().stream()
				.filter(u -> u.idNumber().equals(id) && u.email().toLowerCase(Locale.ROOT).equals(mail.toLowerCase(Locale.ROOT)))
				.findFirst()
				.orElseThrow(AuthService::unauthenticated);
	}

	private static String normalize(String value) {
		return value == null ? "" : value.trim();
	}

	private static AppException unauthenticated() {
		return new AppException(ErrorCode.UNAUTHENTICATED, "ID number and email do not match a registered user");
	}
}
