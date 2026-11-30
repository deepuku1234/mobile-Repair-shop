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
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

	private static final String URL = "spring.datasource.url";

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		String url = environment.getProperty(URL);
		if (url == null) {
			return;
		}
		url = url.trim();
		if (!url.startsWith("postgresql://") && !url.startsWith("postgres://")) {
			return;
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

		Map<String, Object> overrides = new LinkedHashMap<>();
		overrides.put(URL, jdbc.toString());
		String userInfo = uri.getUserInfo();
		if (userInfo != null && !userInfo.isEmpty()) {
			int colon = userInfo.indexOf(':');
			overrides.put("spring.datasource.username", colon < 0 ? userInfo : userInfo.substring(0, colon));
			if (colon >= 0) {
				overrides.put("spring.datasource.password", userInfo.substring(colon + 1));
			}
		}
		environment.getPropertySources().addFirst(new MapPropertySource("databaseUrlFromEnvironment", overrides));
	}
}
