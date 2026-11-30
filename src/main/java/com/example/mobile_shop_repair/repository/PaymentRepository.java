package com.example.mobile_shop_repair.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.Payment;

@Repository
public class PaymentRepository {

	private final JdbcClient jdbc;

	public PaymentRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Payment> findByJob(long jobId) {
		return jdbc.sql("SELECT id, amount, method, paid_at FROM payment WHERE job_id = :id ORDER BY id")
				.param("id", jobId).query(Payment.class).list();
	}

	public void insert(long jobId, BigDecimal amount, String method) {
		jdbc.sql("INSERT INTO payment (job_id, amount, method) VALUES (:j, :a, :m)")
				.param("j", jobId).param("a", amount).param("m", method).update();
	}

	public BigDecimal totalSince(LocalDateTime from) {
		return jdbc.sql("SELECT COALESCE(SUM(amount), 0) FROM payment WHERE paid_at >= :from")
				.param("from", from).query(BigDecimal.class).single();
	}
}
