package com.codeday.rooms.auth;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.domain.Role;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentUserTest {

	@Test
	void requireAcceptsTheUsersOwnRole() {
		assertThatCode(() -> new CurrentUser("333333334", Role.ADMIN).require(Role.ADMIN)).doesNotThrowAnyException();
	}

	@Test
	void forbiddenMessagesNameTheRoleInPlainWords() {
		assertThatThrownBy(() -> new CurrentUser("111111118", Role.STUDENT).require(Role.ADMIN))
				.hasMessage("Only administrators can do this");
		assertThatThrownBy(() -> new CurrentUser("333333334", Role.ADMIN).require(Role.STUDENT))
				.hasMessage("Only students can do this");
	}

	@Test
	void requireRejectsAnotherRoleAsForbidden() {
		assertThatThrownBy(() -> new CurrentUser("111111118", Role.STUDENT).require(Role.ADMIN))
				.isInstanceOf(AppException.class)
				.extracting(e -> ((AppException) e).code())
				.isEqualTo(ErrorCode.FORBIDDEN);
	}
}
