package com.example.mobile_shop_repair.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.AppUser;
import com.example.mobile_shop_repair.model.Credentials;

@Repository
public class UserRepository {

	private final JdbcClient jdbc;

	public UserRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<Credentials> findCredentials(String username) {
		return jdbc.sql("SELECT username, password, role FROM app_user WHERE LOWER(username) = LOWER(:u)")
				.param("u", username).query(Credentials.class).optional();
	}

	public List<AppUser> findAll() {
		return jdbc.sql("SELECT id, username, role FROM app_user ORDER BY username")
				.query(AppUser.class).list();
	}

	public Optional<AppUser> findById(long id) {
		return jdbc.sql("SELECT id, username, role FROM app_user WHERE id = :id")
				.param("id", id).query(AppUser.class).optional();
	}

	public Optional<AppUser> findByUsername(String username) {
		return jdbc.sql("SELECT id, username, role FROM app_user WHERE username = :u")
				.param("u", username).query(AppUser.class).optional();
	}

	public List<String> findStaffUsernames() {
		return jdbc.sql("SELECT username FROM app_user WHERE role IN ('ADMIN', 'TECHNICIAN') ORDER BY username")
				.query(String.class).list();
	}

	public long count() {
		return jdbc.sql("SELECT COUNT(*) FROM app_user").query(Long.class).single();
	}

	public void insert(String username, String encodedPassword, String role) {
		jdbc.sql("INSERT INTO app_user (username, password, role) VALUES (:u, :p, :r)")
				.param("u", username).param("p", encodedPassword).param("r", role).update();
	}

	public int updatePassword(String username, String encodedPassword) {
		return jdbc.sql("UPDATE app_user SET password = :p WHERE LOWER(username) = LOWER(:u)")
				.param("p", encodedPassword).param("u", username).update();
	}

	public int delete(long id) {
		return jdbc.sql("DELETE FROM app_user WHERE id = :id").param("id", id).update();
	}
}
