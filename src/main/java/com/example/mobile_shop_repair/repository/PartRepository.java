package com.example.mobile_shop_repair.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.Part;

@Repository
public class PartRepository {

	private static final String SELECT = "SELECT id, name, sku, quantity, min_quantity, unit_price FROM part";

	private final JdbcClient jdbc;

	public PartRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Part> findAll() {
		return jdbc.sql(SELECT + " ORDER BY name").query(Part.class).list();
	}

	public List<Part> findLowStock() {
		return jdbc.sql(SELECT + " WHERE quantity <= min_quantity ORDER BY name").query(Part.class).list();
	}

	public Optional<Part> findById(long id) {
		return jdbc.sql(SELECT + " WHERE id = :id").param("id", id).query(Part.class).optional();
	}

	public long insert(Part p) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("INSERT INTO part (name, sku, quantity, min_quantity, unit_price) VALUES (:n, :s, :q, :m, :p)")
				.param("n", p.name()).param("s", p.sku()).param("q", p.quantity())
				.param("m", p.minQuantity()).param("p", p.unitPrice())
				.update(keys, "id");
		return keys.getKey().longValue();
	}

	public int update(long id, Part p) {
		return jdbc.sql("""
				UPDATE part SET name = :n, sku = :s, quantity = :q, min_quantity = :m, unit_price = :p
				WHERE id = :id
				""")
				.param("n", p.name()).param("s", p.sku()).param("q", p.quantity())
				.param("m", p.minQuantity()).param("p", p.unitPrice()).param("id", id)
				.update();
	}

	public int delete(long id) {
		return jdbc.sql("DELETE FROM part WHERE id = :id").param("id", id).update();
	}

	/** Atomically removes stock. Returns false when there is not enough quantity. */
	public boolean decrementStock(long id, int qty) {
		return jdbc.sql("UPDATE part SET quantity = quantity - :q WHERE id = :id AND quantity >= :q")
				.param("q", qty).param("id", id).update() > 0;
	}

	public void incrementStock(long id, int qty) {
		jdbc.sql("UPDATE part SET quantity = quantity + :q WHERE id = :id")
				.param("q", qty).param("id", id).update();
	}
}
