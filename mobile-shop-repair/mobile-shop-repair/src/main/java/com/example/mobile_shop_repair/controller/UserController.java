package com.example.mobile_shop_repair.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.CreateUserRequest;
import com.example.mobile_shop_repair.dto.CurrentUser;
import com.example.mobile_shop_repair.model.AppUser;
import com.example.mobile_shop_repair.service.UserService;

@RestController
@RequestMapping("/api")
public class UserController {

	private final UserService service;

	public UserController(UserService service) {
		this.service = service;
	}

	@GetMapping("/me")
	public CurrentUser me(Authentication auth) {
		String role = auth.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
		return new CurrentUser(auth.getName(), role);
	}

	record PasswordChange(String currentPassword, String newPassword) {
	}

	@PostMapping("/me/password")
	public ResponseEntity<Void> changePassword(@RequestBody PasswordChange body, Authentication auth) {
		service.changePassword(auth.getName(), body.currentPassword(), body.newPassword());
		return ResponseEntity.noContent().build();
	}

	/** Usernames that can be assigned to repair jobs. */
	@GetMapping("/staff")
	public List<String> staff() {
		return service.staff();
	}

	@GetMapping("/users")
	public List<AppUser> list() {
		return service.list();
	}

	@PostMapping("/users")
	public ResponseEntity<AppUser> create(@RequestBody CreateUserRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(service.create(body.username(), body.password(), body.role()));
	}

	@DeleteMapping("/users/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id, Authentication auth) {
		service.delete(id, auth.getName());
		return ResponseEntity.noContent().build();
	}
}
