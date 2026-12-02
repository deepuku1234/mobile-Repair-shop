package com.example.mobile_shop_repair.repository;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.OtpAttempt;

/**
 * Storage for one-time codes. All time arithmetic is done by the database clock, so there is no
 * time-zone or clock-difference problem between the app and the database.
 */
@Repository
public class OtpRepository {

	private final JdbcClient jdbc;

	public OtpRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Waits for any other request about the same phone number or connection to finish, until this
	 * transaction ends. Without it, a burst of simultaneous requests could all pass the "codes per hour"
	 * check before any of them was counted. Always lock the phone first, then the connection.
	 */
	public void lock(String kind, String key) {
		jdbc.sql("SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtext(:k))) AS locked")
				.param("k", kind + ":" + key).query(Integer.class).single();
	}

	/** Seconds still to wait before another code may be sent to this number for this purpose; 0 or less means none. */
	public long cooldownSecondsLeft(String phoneKey, String purpose, int cooldownSeconds) {
		return jdbc.sql("""
				SELECT CEIL(:s - EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - MAX(created_at))))
				FROM otp_code WHERE phone_key = :p AND purpose = :pu
				""").param("s", cooldownSeconds).param("p", phoneKey).param("pu", purpose)
				.query(Double.class).optional().map(Double::longValue).orElse(0L);
	}

	public long countForPhoneSince(String phoneKey, int seconds) {
		return jdbc.sql("""
				SELECT COUNT(*) FROM otp_code
				WHERE phone_key = :p AND created_at > CURRENT_TIMESTAMP - (:s * INTERVAL '1 second')
				""").param("p", phoneKey).param("s", seconds).query(Long.class).single();
	}

	public long countForClientSince(String clientKey, int seconds) {
		return jdbc.sql("""
				SELECT COUNT(*) FROM otp_code
				WHERE client_key = :c AND created_at > CURRENT_TIMESTAMP - (:s * INTERVAL '1 second')
				""").param("c", clientKey).param("s", seconds).query(Long.class).single();
	}

	/** Makes every earlier unused code for this number and purpose useless, so only the newest one works. */
	public void invalidateLive(String phoneKey, String purpose) {
		jdbc.sql("""
				UPDATE otp_code SET used_at = CURRENT_TIMESTAMP
				WHERE phone_key = :p AND purpose = :pu AND used_at IS NULL
				""").param("p", phoneKey).param("pu", purpose).update();
	}

	public long insert(String phoneKey, String purpose, String codeHash, String clientKey, int ttlSeconds) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("""
				INSERT INTO otp_code (phone_key, purpose, code_hash, client_key, expires_at)
				VALUES (:p, :pu, :h, :c, CURRENT_TIMESTAMP + (:ttl * INTERVAL '1 second'))
				""").param("p", phoneKey).param("pu", purpose).param("h", codeHash).param("c", clientKey)
				.param("ttl", ttlSeconds).update(keys, "id");
		return keys.getKey().longValue();
	}

	/**
	 * Counts one try against the newest live code for this number and purpose, and returns it. Counting
	 * happens here, in the same statement that finds the code, BEFORE the code is compared. That way a
	 * flood of simultaneous guesses cannot each get a "free" look at the code: every one is counted, and
	 * once the limit is reached none are answered. Empty when there is no live code or it has run out of tries.
	 */
	public Optional<OtpAttempt> takeAttempt(String phoneKey, String purpose, int maxAttempts) {
		return jdbc.sql("""
				UPDATE otp_code SET attempts = attempts + 1
				WHERE id = (SELECT id FROM otp_code
				            WHERE phone_key = :p AND purpose = :pu AND used_at IS NULL
				              AND expires_at > CURRENT_TIMESTAMP
				            ORDER BY id DESC LIMIT 1)
				  AND used_at IS NULL AND expires_at > CURRENT_TIMESTAMP AND attempts < :max
				RETURNING id, code_hash, attempts
				""").param("p", phoneKey).param("pu", purpose).param("max", maxAttempts)
				.query(OtpAttempt.class).optional();
	}

	/** Marks a code as used. True for exactly one caller, so a correct code cannot be spent twice. */
	public boolean markUsed(long id) {
		return jdbc.sql("UPDATE otp_code SET used_at = CURRENT_TIMESTAMP WHERE id = :id AND used_at IS NULL")
				.param("id", id).update() == 1;
	}

	/** Removes a code that could not be delivered, so a failure on our side does not count against the customer. */
	public void delete(long id) {
		jdbc.sql("DELETE FROM otp_code WHERE id = :id").param("id", id).update();
	}

	/** Tidy-up: codes are only needed for the hourly counts, so a day is plenty. */
	public void deleteOlderThan(int seconds) {
		jdbc.sql("DELETE FROM otp_code WHERE created_at < CURRENT_TIMESTAMP - (:s * INTERVAL '1 second')")
				.param("s", seconds).update();
	}
}
