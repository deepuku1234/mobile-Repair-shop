package com.example.mobile_shop_repair.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.PhoneModel;
import com.example.mobile_shop_repair.model.PriceCell;
import com.example.mobile_shop_repair.model.RepairIssue;
import com.example.mobile_shop_repair.model.RepairPriceItem;

@Repository
public class RepairPriceRepository {

	/** Prices per INSERT statement: 500 x 3 values stays far below PostgreSQL's parameter limit. */
	private static final int BULK_CHUNK = 500;

	private final JdbcClient jdbc;

	public RepairPriceRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<PhoneModel> activeModels() {
		return jdbc.sql("SELECT id, brand, model FROM phone_model WHERE active ORDER BY brand, model")
				.query(PhoneModel.class).list();
	}

	/** The brand exactly as already stored ("Samsung" for "samsung"), if any model uses it. */
	public Optional<String> existingBrandSpelling(String brand) {
		return jdbc.sql("SELECT brand FROM phone_model WHERE LOWER(brand) = LOWER(:b) ORDER BY id LIMIT 1")
				.param("b", brand).query(String.class).optional();
	}

	/** Whether this brand and model is already in the list (ignoring case), active or not. */
	public boolean modelNameExists(String brand, String model) {
		return jdbc.sql("SELECT COUNT(*) FROM phone_model WHERE LOWER(brand) = LOWER(:b) AND LOWER(model) = LOWER(:m)")
				.param("b", brand).param("m", model).query(Long.class).single() > 0;
	}

	/** Staff view: every active issue, with a null price when none is set for the model yet. */
	public List<RepairPriceItem> allIssuesForModel(long modelId) {
		return jdbc.sql("""
				SELECT i.id AS issue_id, i.name AS issue, p.price
				FROM repair_issue i
				LEFT JOIN repair_price p ON p.issue_id = i.id AND p.model_id = :id
				WHERE i.active
				ORDER BY i.name
				""")
				.param("id", modelId).query(RepairPriceItem.class).list();
	}

	/** The repair issues the shop offers, A to Z. */
	public List<RepairIssue> activeIssues() {
		return jdbc.sql("SELECT id, name FROM repair_issue WHERE active ORDER BY name")
				.query(RepairIssue.class).list();
	}

	/** Every price set for the models of one brand (ignoring case), for editing them side by side. */
	public List<PriceCell> pricesForBrand(String brand) {
		return jdbc.sql("""
				SELECT p.model_id, p.issue_id, p.price
				FROM repair_price p JOIN phone_model m ON m.id = p.model_id
				WHERE m.active AND LOWER(m.brand) = LOWER(:b)
				""")
				.param("b", brand).query(PriceCell.class).list();
	}

	/**
	 * Adds or changes many prices at once, in groups so one request never grows too large. With
	 * overwrite=false a price that is already set is left alone. A price that already has the same value
	 * is not rewritten. Returns how many prices were actually added or changed. Call it inside a
	 * transaction so a failure part-way saves nothing.
	 */
	public int upsertPrices(List<PriceCell> cells, boolean overwrite) {
		int changed = 0;
		for (int from = 0; from < cells.size(); from += BULK_CHUNK) {
			List<PriceCell> part = cells.subList(from, Math.min(from + BULK_CHUNK, cells.size()));
			// Only the placeholders are built into the SQL text; every value is passed as a parameter.
			StringBuilder sql = new StringBuilder("INSERT INTO repair_price (model_id, issue_id, price) VALUES ");
			for (int i = 0; i < part.size(); i++) {
				sql.append(i == 0 ? "" : ", ").append("(:m").append(i).append(", :i").append(i)
						.append(", :p").append(i).append(')');
			}
			sql.append(overwrite
					? " ON CONFLICT (model_id, issue_id) DO UPDATE SET price = EXCLUDED.price"
							+ " WHERE repair_price.price IS DISTINCT FROM EXCLUDED.price"
					: " ON CONFLICT (model_id, issue_id) DO NOTHING");
			JdbcClient.StatementSpec statement = jdbc.sql(sql.toString());
			for (int i = 0; i < part.size(); i++) {
				PriceCell c = part.get(i);
				statement = statement.param("m" + i, c.modelId()).param("i" + i, c.issueId())
						.param("p" + i, c.price());
			}
			changed += statement.update();
		}
		return changed;
	}

	public boolean modelExists(long id) {
		return jdbc.sql("SELECT COUNT(*) FROM phone_model WHERE id = :id").param("id", id)
				.query(Long.class).single() > 0;
	}

	public boolean issueExists(long id) {
		return jdbc.sql("SELECT COUNT(*) FROM repair_issue WHERE id = :id").param("id", id)
				.query(Long.class).single() > 0;
	}

	public void upsertPrice(long modelId, long issueId, BigDecimal price) {
		jdbc.sql("""
				INSERT INTO repair_price (model_id, issue_id, price) VALUES (:m, :i, :p)
				ON CONFLICT (model_id, issue_id) DO UPDATE SET price = EXCLUDED.price
				""")
				.param("m", modelId).param("i", issueId).param("p", price).update();
	}

	public long insertModel(String brand, String model) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("INSERT INTO phone_model (brand, model) VALUES (:b, :m)")
				.param("b", brand).param("m", model).update(keys, "id");
		return keys.getKey().longValue();
	}

	public void copyPrices(long fromModelId, long toModelId) {
		jdbc.sql("""
				INSERT INTO repair_price (model_id, issue_id, price)
				SELECT :to, issue_id, price FROM repair_price WHERE model_id = :from
				""")
				.param("from", fromModelId).param("to", toModelId).update();
	}

	/** Price for a device and issue, matched by name (ignoring case). Empty when either is not in the list. */
	public Optional<BigDecimal> findPrice(String brand, String model, String issue) {
		return jdbc.sql("""
				SELECT p.price
				FROM repair_price p
				JOIN phone_model m ON m.id = p.model_id
				JOIN repair_issue i ON i.id = p.issue_id
				WHERE m.active AND i.active
				  AND LOWER(m.brand) = LOWER(:brand) AND LOWER(m.model) = LOWER(:model)
				  AND LOWER(i.name) = LOWER(:issue)
				""")
				.param("brand", brand).param("model", model).param("issue", issue)
				.query(BigDecimal.class).optional();
	}

	public List<RepairPriceItem> pricesForModel(long modelId) {
		return jdbc.sql("""
				SELECT i.id AS issue_id, i.name AS issue, p.price
				FROM repair_price p JOIN repair_issue i ON i.id = p.issue_id
				WHERE p.model_id = :id AND i.active
				ORDER BY i.name
				""")
				.param("id", modelId).query(RepairPriceItem.class).list();
	}
}
