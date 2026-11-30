package com.example.mobile_shop_repair.controller;

import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public status endpoints. Neither needs a database to answer, so they can be used to check that
 * the app is deployed and reachable even when the database is not.
 */
@RestController
@RequestMapping("/api/public")
public class HealthController {

	private final DataSource dataSource;

	public HealthController(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	/** Never touches the database. Use this as the hosting platform's health check. */
	@GetMapping("/ping")
	public Map<String, Object> ping() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("status", "UP");
		body.put("time", Instant.now().toString());
		return body;
	}

	/** Reports the database state without failing when it is down (always answers HTTP 200). */
	@GetMapping("/health")
	public Map<String, Object> health() {
		Map<String, Object> body = ping();
		body.put("database", databaseUp() ? "UP" : "DOWN");
		return body;
	}

	private boolean databaseUp() {
		try (Connection c = dataSource.getConnection()) {
			return c.isValid(2);
		}
		catch (Exception e) {
			return false;
		}
	}
}
