package com.example.mobile_shop_repair.config;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Accepts a database URL exactly as Neon (and Render, Heroku, ...) show it, for example
 * {@code postgresql://user:pass@host/db?sslmode=require&channel_binding=require}, and turns it into
 * the {@code jdbc:postgresql://host/db?...} form that JDBC needs. A user name and password inside the
 * URL become the datasource user name and password. URLs that already start with "jdbc:" are untouched.
 *
 * <p>Flyway takes a lock that does not work through Neon's connection pooler, so when the main URL points
 * at a "-pooler" host and no migration URL is configured, Flyway is pointed at the direct host instead.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

	private static final String URL = "spring.datasource.url";
	private static final String FLYWAY_URL = "spring.flyway.url";

	/** A JDBC URL plus the credentials that were embedded in the original URL, if any. */
	record Converted(String jdbcUrl, String username, String password) {
	}

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		String url = environment.getProperty(URL);
		if (url == null) {
			return;
		}
		Map<String, Object> overrides = new LinkedHashMap<>();

		Converted main = convert(url);
		String jdbcUrl = url.trim();
		if (main != null) {
			jdbcUrl = main.jdbcUrl();
			overrides.put(URL, jdbcUrl);
			putCredentials(overrides, "spring.datasource.username", "spring.datasource.password", main);
		}

		boolean flywayHasOwnUrl = false;
		String flyway = environment.getProperty(FLYWAY_URL);
		if (flyway != null && !flyway.isBlank()) {
			flywayHasOwnUrl = true;
			Converted migration = convert(flyway);
			if (migration != null) {
				overrides.put(FLYWAY_URL, migration.jdbcUrl());
				putCredentials(overrides, "spring.flyway.user", "spring.flyway.password", migration);
			}
		}
		else if (jdbcUrl.contains("-pooler.")) {
			flywayHasOwnUrl = true;
			overrides.put(FLYWAY_URL, jdbcUrl.replace("-pooler.", "."));
		}

		if (flywayHasOwnUrl) {
			// Flyway does NOT reuse the datasource login once it has its own URL (it would fall back to the
			// operating system user name), so hand it the datasource credentials unless it has its own.
			copyIfAbsent(environment, overrides, "spring.flyway.user", "spring.datasource.username");
			copyIfAbsent(environment, overrides, "spring.flyway.password", "spring.datasource.password");
		}

		if (!overrides.isEmpty()) {
			environment.getPropertySources().addFirst(new MapPropertySource("databaseUrlFromEnvironment", overrides));
		}
	}

	/** Sets spring.flyway.{field} from spring.datasource.{field} when Flyway has no value of its own. */
	private static void copyIfAbsent(ConfigurableEnvironment environment, Map<String, Object> overrides,
			String flywayKey, String datasourceKey) {
		if (overrides.containsKey(flywayKey)) {
			return;
		}
		String own = environment.getProperty(flywayKey);
		if (own != null && !own.isBlank()) {
			return;
		}
		Object fromOverrides = overrides.get(datasourceKey);
		String value = fromOverrides != null ? fromOverrides.toString() : environment.getProperty(datasourceKey);
		if (value != null) {
			overrides.put(flywayKey, value);
		}
	}

	private static void putCredentials(Map<String, Object> overrides, String userKey, String passwordKey, Converted c) {
		if (c.username() != null) {
			overrides.put(userKey, c.username());
		}
		if (c.password() != null) {
			overrides.put(passwordKey, c.password());
		}
	}

	/** Returns null when the URL is not in the postgresql:// form (so it needs no conversion). */
	static Converted convert(String raw) {
		String url = raw == null ? "" : raw.trim();
		if (!url.startsWith("postgresql://") && !url.startsWith("postgres://")) {
			return null;
		}
		URI uri = URI.create(url.replaceFirst("^postgres(ql)?://", "http://"));
		StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
		if (uri.getPort() != -1) {
			jdbc.append(':').append(uri.getPort());
		}
		jdbc.append(uri.getRawPath() == null ? "" : uri.getRawPath());
		if (uri.getRawQuery() != null) {
			// pgjdbc spells this option channelBinding; Neon's connection string uses channel_binding.
			jdbc.append('?').append(uri.getRawQuery().replace("channel_binding=", "channelBinding="));
		}
		String user = null;
		String password = null;
		String userInfo = uri.getUserInfo();
		if (userInfo != null && !userInfo.isEmpty()) {
			int colon = userInfo.indexOf(':');
			user = colon < 0 ? userInfo : userInfo.substring(0, colon);
			password = colon < 0 ? null : userInfo.substring(colon + 1);
		}
		return new Converted(jdbc.toString(), user, password);
	}
}
