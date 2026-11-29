package com.example.mobile_shop_repair.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.Customer;

@Repository
public class CustomerRepository {

	private static final String SELECT = """
			SELECT c.id, c.name, c.phone, c.email, c.created_at,
			       (SELECT COUNT(*) FROM repair_job j WHERE j.customer_id = c.id) AS job_count
			FROM customer c
			""";

	private final JdbcClient jdbc;

	public CustomerRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Customer> findAll(String search) {
		String s = search == null ? "" : search.trim().toLowerCase();
		return jdbc.sql(SELECT + """
				WHERE (:q = '' OR LOWER(c.name) LIKE :like OR LOWER(c.phone) LIKE :like
				       OR LOWER(COALESCE(c.email, '')) LIKE :like)
				ORDER BY c.name
				""")
				.param("q", s).param("like", "%" + s + "%")
				.query(Customer.class).list();
	}

	public Optional<Customer> findById(long id) {
		return jdbc.sql(SELECT + " WHERE c.id = :id").param("id", id)
				.query(Customer.class).optional();
	}

	public Optional<Long> findIdByPhone(String phone) {
		return jdbc.sql("SELECT id FROM customer WHERE phone = :p").param("p", phone)
				.query(Long.class).optional();
	}

	public long insert(String name, String phone) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("INSERT INTO customer (name, phone) VALUES (:n, :p)")
				.param("n", name).param("p", phone).update(keys, "id");
		return keys.getKey().longValue();
	}

	public int update(long id, String name, String email) {
		return jdbc.sql("UPDATE customer SET name = :n, email = :e WHERE id = :id")
				.param("n", name).param("e", email).param("id", id).update();
	}
}
