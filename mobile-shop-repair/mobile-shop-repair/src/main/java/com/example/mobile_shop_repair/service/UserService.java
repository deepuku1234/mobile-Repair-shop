package com.example.mobile_shop_repair.service;

import java.util.List;
import java.util.Set;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.AppUser;
import com.example.mobile_shop_repair.model.Credentials;
import com.example.mobile_shop_repair.repository.UserRepository;
import com.example.mobile_shop_repair.util.Validation;

/** User management and the Spring Security user lookup. */
@Service
public class UserService implements UserDetailsService {

	private static final Set<String> ROLES = Set.of("ADMIN", "TECHNICIAN", "FRONTDESK");

	private final UserRepository users;
	private final PasswordEncoder encoder;

	public UserService(UserRepository users, PasswordEncoder encoder) {
		this.users = users;
		this.encoder = encoder;
	}

	@Override
	public UserDetails loadUserByUsername(String username) {
		Credentials c = users.findCredentials(username)
				.orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
		return User.withUsername(c.username()).password(c.password()).roles(c.role()).build();
	}

	public List<AppUser> list() {
		return users.findAll();
	}

	public List<String> staff() {
		return users.findStaffUsernames();
	}

	public boolean hasUsers() {
		return users.count() > 0;
	}

	public AppUser create(String username, String password, String role) {
		String name = Validation.required(username, "username", 50);
		String normalizedRole = role == null ? "" : role.trim().toUpperCase();
		// Plain names ("ravi.k") and email addresses ("someone@gmail.com") are both allowed.
		if (!name.matches("[A-Za-z0-9_.+@-]{3,50}")) {
			throw new BadRequestException(
					"username must be 3-50 characters: letters, digits, '.', '_', '-', or an email address");
		}
		if (password == null || password.length() < 8 || password.length() > 72) {
			throw new BadRequestException("password must be 8-72 characters");
		}
		if (!ROLES.contains(normalizedRole)) {
			throw new BadRequestException("role must be one of " + ROLES);
		}
		users.insert(name, encoder.encode(password), normalizedRole);
		return users.findByUsername(name).orElseThrow();
	}

	/** Lets a signed-in user replace their own password. The current password must be given again. */
	public void changePassword(String username, String currentPassword, String newPassword) {
		Credentials c = users.findCredentials(username)
				.orElseThrow(() -> new NotFoundException("User", 0));
		if (currentPassword == null || !encoder.matches(currentPassword, c.password())) {
			throw new BadRequestException("The current password is not correct");
		}
		if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 72) {
			throw new BadRequestException("The new password must be 8-72 characters");
		}
		if (newPassword.equals(currentPassword)) {
			throw new BadRequestException("The new password must be different from the current one");
		}
		users.updatePassword(c.username(), encoder.encode(newPassword));
	}

	public void delete(long id, String currentUsername) {
		AppUser target = users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
		if (target.username().equalsIgnoreCase(currentUsername)) {
			throw new BadRequestException("You cannot delete your own account");
		}
		users.delete(id);
	}
}
