package com.example.mobile_shop_repair.support;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/** One real PostgreSQL per test run (no Docker), with a separate empty database for each caller. */
public final class TestDatabase {

	private static EmbeddedPostgres postgres;

	private TestDatabase() {
	}

	private static synchronized EmbeddedPostgres postgres() {
		if (postgres == null) {
			try {
				postgres = EmbeddedPostgres.builder().start();
			}
			catch (IOException e) {
				throw new IllegalStateException("Could not start the embedded PostgreSQL", e);
			}
			EmbeddedPostgres started = postgres;
			Runtime.getRuntime().addShutdownHook(new Thread(() -> {
				try {
					started.close();
				}
				catch (IOException ignored) {
					// nothing useful to do while the JVM is exiting
				}
			}));
		}
		return postgres;
	}

	/** Creates a new empty database and returns its name. */
	public static String createDatabase() {
		String name = "t" + UUID.randomUUID().toString().replace("-", "");
		try (Connection c = postgres().getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
			s.execute("CREATE DATABASE " + name);
		}
		catch (SQLException e) {
			throw new IllegalStateException(e);
		}
		return name;
	}

	public static String jdbcUrl(String database) {
		return "jdbc:postgresql://localhost:" + postgres().getPort() + "/" + database;
	}

	public static String username() {
		return "postgres";
	}

	public static String password() {
		return "postgres";
	}
}
