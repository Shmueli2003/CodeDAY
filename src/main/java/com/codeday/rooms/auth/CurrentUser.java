package com.codeday.rooms.auth;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Role;

/**
 * The user making the request, taken from the X-User-Id and X-User-Email
 * headers. Declare it as a controller parameter; a request without a matching
 * user is rejected as UNAUTHENTICATED before the controller runs.
 */
public record CurrentUser(String idNumber, Role role) {

	/** Rejects the request as FORBIDDEN unless the user has this role. */
	public void require(Role required) {
		if (role != required) {
			String who = required == Role.ADMIN ? "administrators" : "students";
			throw new AppException(ErrorCode.FORBIDDEN, "Only " + who + " can do this");
		}
	}
}
