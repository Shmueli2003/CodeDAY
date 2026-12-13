package com.codeday.rooms.auth;

import com.codeday.rooms.domain.Role;
import com.codeday.rooms.domain.User;
import com.codeday.rooms.storage.UserRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

	public record LoginRequest(String idNumber, String email) {
	}

	public record UserView(String idNumber, String firstName, String lastName, String email, Role role) {

		static UserView of(User user) {
			return new UserView(user.idNumber(), user.firstName(), user.lastName(), user.email(), user.role());
		}
	}

	private final AuthService auth;
	private final UserRepository users;

	public AuthController(AuthService auth, UserRepository users) {
		this.auth = auth;
		this.users = users;
	}

	/** Checks an ID number and email pair. The client then sends them as headers on every request. */
	@PostMapping("/login")
	public UserView login(@RequestBody LoginRequest request) {
		return UserView.of(auth.authenticate(request.idNumber(), request.email()));
	}

	/** The user named by the identification headers. */
	@GetMapping("/me")
	public UserView me(CurrentUser current) {
		return users.findAll().stream()
				.filter(u -> u.idNumber().equals(current.idNumber()))
				.findFirst()
				.map(UserView::of)
				.orElseThrow();
	}
}
