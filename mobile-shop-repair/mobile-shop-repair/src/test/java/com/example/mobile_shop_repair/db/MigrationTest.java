package com.example.mobile_shop_repair.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import com.example.mobile_shop_repair.support.TestDatabase;

/** Runs the migrations against a real PostgreSQL, both on an empty database and on a pre-Flyway one. */
class MigrationTest {

	private static Flyway flyway(String url) {
		return Flyway.configure()
				.dataSource(url, TestDatabase.username(), TestDatabase.password())
				.locations("classpath:db/migration")
				.baselineOnMigrate(true)
				.baselineVersion("1")
				.load();
	}

	private static JdbcClient jdbc(String url) throws SQLException {
		Connection c = DriverManager.getConnection(url, TestDatabase.username(), TestDatabase.password());
		return JdbcClient.create(new SingleConnectionDataSource(c, true));
	}

	@Test
	void emptyDatabaseGetsTheWholeSchemaAndSeedData() throws Exception {
		String url = TestDatabase.jdbcUrl(TestDatabase.createDatabase());

		var result = flyway(url).migrate();

		assertThat(result.success).isTrue();
		assertThat(result.migrationsExecuted).isEqualTo(4);
		JdbcClient db = jdbc(url);
		assertThat(db.sql("SELECT COUNT(*) FROM phone_model").query(Long.class).single()).isEqualTo(100);
		assertThat(db.sql("SELECT COUNT(*) FROM repair_issue").query(Long.class).single()).isEqualTo(8);
		assertThat(db.sql("SELECT COUNT(*) FROM repair_price").query(Long.class).single()).isEqualTo(800);
		assertThat(db.sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_name = 'appointment' "
				+ "AND column_name = 'estimated_price'").query(Long.class).single()).isEqualTo(1);
		assertThat(db.sql("SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'whatsapp_message'")
				.query(Long.class).single()).isEqualTo(1);
	}

	@Test
	void databaseCreatedBeforeFlywayIsAdoptedAndKeepsItsData() throws Exception {
		String url = TestDatabase.jdbcUrl(TestDatabase.createDatabase());
		// Recreate the live situation: the old startup script already ran, so tables and data exist
		// but there is no Flyway history.
		try (Connection c = DriverManager.getConnection(url, TestDatabase.username(), TestDatabase.password())) {
			ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V1__baseline.sql"));
			c.createStatement().execute("INSERT INTO customer (name, phone) VALUES ('Existing Customer', '9000000001')");
			c.createStatement().execute("UPDATE repair_price SET price = 1234 WHERE id = (SELECT MIN(id) FROM repair_price)");
		}

		var result = flyway(url).migrate();

		assertThat(result.success).isTrue();
		assertThat(result.migrationsExecuted).as("V2 to V4 run; V1 is the baseline").isEqualTo(3);
		JdbcClient db = jdbc(url);
		assertThat(db.sql("SELECT name FROM customer").query(String.class).single()).isEqualTo("Existing Customer");
		assertThat(db.sql("SELECT COUNT(*) FROM repair_price WHERE price = 1234").query(Long.class).single())
				.as("edited prices survive").isEqualTo(1);
		assertThat(db.sql("SELECT COUNT(*) FROM phone_model").query(Long.class).single()).isEqualTo(100);
		assertThat(db.sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_name = 'appointment' "
				+ "AND column_name = 'estimated_price'").query(Long.class).single()).isEqualTo(1);
	}

	@Test
	void afterMigrationManyCustomersShareATimeButOnePhoneCannotRepeatIt() throws Exception {
		String url = TestDatabase.jdbcUrl(TestDatabase.createDatabase());
		try (Connection c = DriverManager.getConnection(url, TestDatabase.username(), TestDatabase.password())) {
			// The old rule, as on the live database before this change: one active booking per time.
			ScriptUtils.executeSqlScript(c, new ClassPathResource("db/migration/V1__baseline.sql"));
			assertThatThrownBy(() -> {
				insertBooking(c, "9000000001");
				insertBooking(c, "9000000002");
			}).as("old rule rejects a second customer").isInstanceOf(SQLException.class);
			c.createStatement().execute("DELETE FROM appointment");
		}

		flyway(url).migrate();

		try (Connection c = DriverManager.getConnection(url, TestDatabase.username(), TestDatabase.password())) {
			insertBooking(c, "9000000001");
			insertBooking(c, "9000000002");
			insertBooking(c, "9000000003");
			assertThatThrownBy(() -> insertBooking(c, "9000000001"))
					.as("the same phone cannot hold the same time twice").isInstanceOf(SQLException.class);
			c.createStatement().execute("UPDATE appointment SET status = 'CANCELLED' WHERE phone_key = '9000000001'");
			insertBooking(c, "9000000001");
		}
	}

	private static void insertBooking(Connection c, String phoneKey) throws SQLException {
		c.createStatement().execute("""
				INSERT INTO appointment (customer_name, phone, phone_key, device_brand, device_model, issue,
				                         appointment_date, slot_time, status)
				VALUES ('Test', '%s', '%s', 'Samsung', 'Galaxy A35', 'Screen', '2030-01-07', '10:00', 'BOOKED')
				""".formatted(phoneKey, phoneKey));
	}

	@Test
	void runningMigrateAgainChangesNothing() throws Exception {
		String url = TestDatabase.jdbcUrl(TestDatabase.createDatabase());
		flyway(url).migrate();

		var again = flyway(url).migrate();

		assertThat(again.success).isTrue();
		assertThat(again.migrationsExecuted).isZero();
	}
}
