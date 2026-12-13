package com.codeday.rooms.auth;

import java.nio.file.Path;
import java.util.List;

import com.codeday.rooms.common.AppException;
import com.codeday.rooms.common.ErrorCode;
import com.codeday.rooms.config.AppProperties;
import com.codeday.rooms.config.JsonConfig;
import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.User;
import com.codeday.rooms.storage.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthServiceTest {

	@TempDir
	Path data;

	AuthService auth;

	private final User dana = new User("111111118", "Dana", "Levi", "dana.levi@campus.ac.il", Role.STUDENT);
	private final User admin = new User("333333334", "Rina", "Katz", "admin@campus.ac.il", Role.ADMIN);

	@BeforeEach
	void setUp() {
		var users = new UserRepository(new AppProperties(data, data, false), JsonConfig.mapper());
		users.saveAll(List.of(dana, admin));
		auth = new AuthService(users);
	}

	@Test
	void matchingIdNumberAndEmailIdentifyTheUser() {
		assertThat(auth.authenticate("111111118", "dana.levi@campus.ac.il")).isEqualTo(dana);
		assertThat(auth.authenticate("333333334", "admin@campus.ac.il").role()).isEqualTo(Role.ADMIN);
	}

	@Test
	void emailIsMatchedIgnoringCaseAndSurroundingSpaces() {
		assertThat(auth.authenticate(" 111111118 ", " Dana.Levi@Campus.ac.il ")).isEqualTo(dana);
	}

	@Test
	void emailOfAnotherUserIsRejected() {
		assertUnauthenticated(() -> auth.authenticate("111111118", "admin@campus.ac.il"));
	}

	@Test
	void unknownIdNumberIsRejected() {
		assertUnauthenticated(() -> auth.authenticate("999999998", "dana.levi@campus.ac.il"));
	}

	@Test
	void missingValuesAreRejected() {
		assertUnauthenticated(() -> auth.authenticate(null, "dana.levi@campus.ac.il"));
		assertUnauthenticated(() -> auth.authenticate("111111118", null));
		assertUnauthenticated(() -> auth.authenticate("", ""));
	}

	private static void assertUnauthenticated(Runnable call) {
		assertThatThrownBy(call::run)
				.isInstanceOf(AppException.class)
				.extracting(e -> ((AppException) e).code())
				.isEqualTo(ErrorCode.UNAUTHENTICATED);
	}
}
