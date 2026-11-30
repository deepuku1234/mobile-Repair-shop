package com.example.mobile_shop_repair.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.SellRequest;

@Repository
public class SellRequestRepository {

	private static final String SELECT = """
			SELECT id, name, phone, brand, model, storage, condition_grade, imei, description,
			       asking_price, offer_price, status, staff_note, used_phone_id, created_at
			FROM sell_request
			""";

	private final JdbcClient jdbc;

	public SellRequestRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<SellRequest> findAll(String status) {
		if (status == null) {
			return jdbc.sql(SELECT + " ORDER BY created_at DESC, id DESC LIMIT 500")
					.query(SellRequest.class).list();
		}
		return jdbc.sql(SELECT + " WHERE status = :s ORDER BY created_at DESC, id DESC LIMIT 500")
				.param("s", status).query(SellRequest.class).list();
	}

	public Optional<SellRequest> findById(long id) {
		return jdbc.sql(SELECT + " WHERE id = :id").param("id", id).query(SellRequest.class).optional();
	}

	/** Open requests (still waiting for staff or the customer) for one phone number. */
	public long countOpenByPhone(String phoneKey) {
		return jdbc.sql("SELECT COUNT(*) FROM sell_request WHERE phone_key = :k AND status IN ('PENDING', 'OFFERED')")
				.param("k", phoneKey).query(Long.class).single();
	}

	/** Reference and phone number must both match, so one customer cannot read another's request. */
	public Optional<SellRequest> findByIdAndPhoneKey(long id, String phoneKey) {
		return jdbc.sql(SELECT + " WHERE id = :id AND phone_key = :k").param("id", id).param("k", phoneKey)
				.query(SellRequest.class).optional();
	}

	public long insert(String name, String phone, String phoneKey, String brand,
			String model, String storage, String grade, String imei, String description, BigDecimal asking) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("""
				INSERT INTO sell_request (name, phone, phone_key, brand, model, storage, condition_grade,
				                          imei, description, asking_price)
				VALUES (:n, :ph, :pk, :br, :mo, :st, :cg, :im, :de, :ap)
				""")
				.param("n", name).param("ph", phone).param("pk", phoneKey).param("br", brand)
				.param("mo", model).param("st", storage).param("cg", grade).param("im", imei)
				.param("de", description).param("ap", asking)
				.update(keys, "id");
		return keys.getKey().longValue();
	}

	/** Only a request that is still PENDING or OFFERED can receive an offer. */
	public int setOffer(long id, BigDecimal offer, String note) {
		return jdbc.sql("""
				UPDATE sell_request SET offer_price = :o, staff_note = :n, status = 'OFFERED'
				WHERE id = :id AND status IN ('PENDING', 'OFFERED')
				""").param("o", offer).param("n", note).param("id", id).update();
	}

	public int reject(long id, String note) {
		return jdbc.sql("""
				UPDATE sell_request SET status = 'REJECTED', staff_note = :n
				WHERE id = :id AND status IN ('PENDING', 'OFFERED')
				""").param("n", note).param("id", id).update();
	}

	/** Only an OFFERED request can be bought, and only once. */
	public int markPurchased(long id, long usedPhoneId) {
		return jdbc.sql("""
				UPDATE sell_request SET status = 'PURCHASED', used_phone_id = :u
				WHERE id = :id AND status = 'OFFERED'
				""").param("u", usedPhoneId).param("id", id).update();
	}

	public int cancel(long id) {
		return jdbc.sql("""
				UPDATE sell_request SET status = 'CANCELLED'
				WHERE id = :id AND status IN ('PENDING', 'OFFERED')
				""").param("id", id).update();
	}
}
