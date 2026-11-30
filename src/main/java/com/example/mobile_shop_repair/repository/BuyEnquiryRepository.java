package com.example.mobile_shop_repair.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.BuyEnquiry;

@Repository
public class BuyEnquiryRepository {

	private static final String SELECT = """
			SELECT e.id, e.used_phone_id, (p.brand || ' ' || p.model) AS phone_title,
			       e.name, e.phone, e.message, e.status, e.created_at
			FROM buy_enquiry e JOIN used_phone p ON p.id = e.used_phone_id
			""";

	private final JdbcClient jdbc;

	public BuyEnquiryRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<BuyEnquiry> findAll(String status) {
		if (status == null) {
			return jdbc.sql(SELECT + " ORDER BY e.created_at DESC, e.id DESC LIMIT 500")
					.query(BuyEnquiry.class).list();
		}
		return jdbc.sql(SELECT + " WHERE e.status = :s ORDER BY e.created_at DESC, e.id DESC LIMIT 500")
				.param("s", status).query(BuyEnquiry.class).list();
	}

	public Optional<BuyEnquiry> findById(long id) {
		return jdbc.sql(SELECT + " WHERE e.id = :id").param("id", id).query(BuyEnquiry.class).optional();
	}

	/** Recent enquiries from one phone number, used to stop one person flooding the shop. */
	public long countRecentByPhone(String phoneKey) {
		return jdbc.sql("""
				SELECT COUNT(*) FROM buy_enquiry
				WHERE phone_key = :k AND created_at > CURRENT_TIMESTAMP - INTERVAL '1 day'
				""").param("k", phoneKey).query(Long.class).single();
	}

	public long insert(long usedPhoneId, String name, String phone, String phoneKey, String message) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("""
				INSERT INTO buy_enquiry (used_phone_id, name, phone, phone_key, message)
				VALUES (:u, :n, :p, :k, :m)
				""")
				.param("u", usedPhoneId).param("n", name).param("p", phone).param("k", phoneKey)
				.param("m", message).update(keys, "id");
		return keys.getKey().longValue();
	}

	public int updateStatus(long id, String status) {
		return jdbc.sql("UPDATE buy_enquiry SET status = :s WHERE id = :id")
				.param("s", status).param("id", id).update();
	}
}
