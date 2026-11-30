package com.example.mobile_shop_repair.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.InvoiceLine;
import com.example.mobile_shop_repair.model.JobPartRef;

/** Parts used on repair jobs. */
@Repository
public class JobPartRepository {

	private final JdbcClient jdbc;

	public JobPartRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<InvoiceLine> findLines(long jobId) {
		return jdbc.sql("""
				SELECT jp.id, p.name AS part_name, jp.quantity, jp.unit_price,
				       jp.quantity * jp.unit_price AS line_total
				FROM job_part jp JOIN part p ON p.id = jp.part_id
				WHERE jp.job_id = :id ORDER BY jp.id
				""").param("id", jobId).query(InvoiceLine.class).list();
	}

	public Optional<JobPartRef> findRef(long lineId, long jobId) {
		return jdbc.sql("SELECT part_id, quantity FROM job_part WHERE id = :l AND job_id = :j")
				.param("l", lineId).param("j", jobId).query(JobPartRef.class).optional();
	}

	public List<JobPartRef> findRefsByJob(long jobId) {
		return jdbc.sql("SELECT part_id, quantity FROM job_part WHERE job_id = :j")
				.param("j", jobId).query(JobPartRef.class).list();
	}

	public void insert(long jobId, long partId, int qty, BigDecimal unitPrice) {
		jdbc.sql("INSERT INTO job_part (job_id, part_id, quantity, unit_price) VALUES (:j, :p, :q, :u)")
				.param("j", jobId).param("p", partId).param("q", qty).param("u", unitPrice).update();
	}

	public void delete(long lineId) {
		jdbc.sql("DELETE FROM job_part WHERE id = :l").param("l", lineId).update();
	}
}
