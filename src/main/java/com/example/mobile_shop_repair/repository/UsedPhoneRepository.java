package com.example.mobile_shop_repair.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.PublicUsedPhone;
import com.example.mobile_shop_repair.model.UsedPhone;

@Repository
public class UsedPhoneRepository {

	private static final String SELECT = """
			SELECT id, brand, model, storage, color, condition_grade, battery_health, imei, description,
			       price, cost_price, sold_price, status, buyer_name, buyer_phone, sold_at, created_at
			FROM used_phone
			""";

	private static final String PUBLIC_SELECT = """
			SELECT id, brand, model, storage, color, condition_grade, battery_health, description, price
			FROM used_phone
			""";

	private final JdbcClient jdbc;

	public UsedPhoneRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Staff list. Both filters are optional. */
	public List<UsedPhone> search(String status, String q) {
		StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
		if (status != null) {
			sql.append(" AND status = :status");
		}
		if (q != null) {
			sql.append(" AND (LOWER(brand) LIKE :q OR LOWER(model) LIKE :q OR LOWER(COALESCE(imei, '')) LIKE :q)");
		}
		sql.append(" ORDER BY created_at DESC, id DESC");
		JdbcClient.StatementSpec spec = jdbc.sql(sql.toString());
		if (status != null) {
			spec = spec.param("status", status);
		}
		if (q != null) {
			spec = spec.param("q", "%" + q.toLowerCase() + "%");
		}
		return spec.query(UsedPhone.class).list();
	}

	public Optional<UsedPhone> findById(long id) {
		return jdbc.sql(SELECT + " WHERE id = :id").param("id", id).query(UsedPhone.class).optional();
	}

	/** Public catalogue: only phones that are still for sale. Filters are optional. */
	public List<PublicUsedPhone> searchPublic(String brand, String q, BigDecimal maxPrice) {
		StringBuilder sql = new StringBuilder(PUBLIC_SELECT).append(" WHERE status = 'AVAILABLE'");
		if (brand != null) {
			sql.append(" AND LOWER(brand) = :brand");
		}
		if (q != null) {
			sql.append(" AND (LOWER(brand) LIKE :q OR LOWER(model) LIKE :q)");
		}
		if (maxPrice != null) {
			sql.append(" AND price <= :maxPrice");
		}
		sql.append(" ORDER BY created_at DESC, id DESC LIMIT 200");
		JdbcClient.StatementSpec spec = jdbc.sql(sql.toString());
		if (brand != null) {
			spec = spec.param("brand", brand.toLowerCase());
		}
		if (q != null) {
			spec = spec.param("q", "%" + q.toLowerCase() + "%");
		}
		if (maxPrice != null) {
			spec = spec.param("maxPrice", maxPrice);
		}
		return spec.query(PUBLIC_ROW).list();
	}

	public Optional<PublicUsedPhone> findPublicById(long id) {
		return jdbc.sql(PUBLIC_SELECT + " WHERE id = :id AND status = 'AVAILABLE'").param("id", id)
				.query(PUBLIC_ROW).optional();
	}

	/** Photo ids are filled in by the service. */
	private static final RowMapper<PublicUsedPhone> PUBLIC_ROW = (rs, n) -> new PublicUsedPhone(
			rs.getLong("id"), rs.getString("brand"), rs.getString("model"), rs.getString("storage"),
			rs.getString("color"), rs.getString("condition_grade"),
			rs.getObject("battery_health", Integer.class), rs.getString("description"),
			rs.getBigDecimal("price"), List.of());

	public long insert(UsedPhone p) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("""
				INSERT INTO used_phone (brand, model, storage, color, condition_grade, battery_health,
				                        imei, description, price, cost_price)
				VALUES (:brand, :model, :storage, :color, :cond, :battery, :imei, :descr, :price, :cost)
				""")
				.param("brand", p.brand()).param("model", p.model()).param("storage", p.storage())
				.param("color", p.color()).param("cond", p.conditionGrade())
				.param("battery", p.batteryHealth()).param("imei", p.imei())
				.param("descr", p.description()).param("price", p.price()).param("cost", p.costPrice())
				.update(keys, "id");
		return keys.getKey().longValue();
	}

	/** Edits a phone that has not been sold. Returns the number of rows changed. */
	public int update(long id, UsedPhone p) {
		return jdbc.sql("""
				UPDATE used_phone SET brand = :brand, model = :model, storage = :storage, color = :color,
				       condition_grade = :cond, battery_health = :battery, imei = :imei,
				       description = :descr, price = :price, cost_price = :cost
				WHERE id = :id AND status <> 'SOLD'
				""")
				.param("brand", p.brand()).param("model", p.model()).param("storage", p.storage())
				.param("color", p.color()).param("cond", p.conditionGrade())
				.param("battery", p.batteryHealth()).param("imei", p.imei())
				.param("descr", p.description()).param("price", p.price()).param("cost", p.costPrice())
				.param("id", id).update();
	}

	/** Moves between AVAILABLE, RESERVED and HIDDEN. Sold phones cannot be changed. */
	public int updateStatus(long id, String status) {
		return jdbc.sql("UPDATE used_phone SET status = :s WHERE id = :id AND status <> 'SOLD'")
				.param("s", status).param("id", id).update();
	}

	/** Marks a phone sold. Returns 0 if it was already sold, so two staff cannot both sell it. */
	public int markSold(long id, BigDecimal soldPrice, String buyerName, String buyerPhone) {
		return jdbc.sql("""
				UPDATE used_phone SET status = 'SOLD', sold_price = :sp, buyer_name = :bn,
				       buyer_phone = :bp, sold_at = CURRENT_TIMESTAMP
				WHERE id = :id AND status <> 'SOLD'
				""")
				.param("sp", soldPrice).param("bn", buyerName).param("bp", buyerPhone)
				.param("id", id).update();
	}

	public int delete(long id) {
		return jdbc.sql("DELETE FROM used_phone WHERE id = :id").param("id", id).update();
	}
}
