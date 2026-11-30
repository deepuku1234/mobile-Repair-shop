package com.example.mobile_shop_repair.repository;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.DashboardSummary.BrandCount;

/** Read-only aggregate queries for the dashboard. */
@Repository
public class DashboardRepository {

	private final JdbcClient jdbc;

	public DashboardRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public long countOpenJobs() {
		return jdbc.sql("SELECT COUNT(*) FROM repair_job WHERE status NOT IN ('DELIVERED', 'CANCELLED')")
				.query(Long.class).single();
	}

	public long countJobs() {
		return jdbc.sql("SELECT COUNT(*) FROM repair_job").query(Long.class).single();
	}

	/** Labor plus parts minus payments, ignoring cancelled jobs. */
	public BigDecimal outstandingBalance() {
		return jdbc.sql("""
				SELECT COALESCE(SUM(j.labor_charge), 0)
				     + COALESCE((SELECT SUM(jp.quantity * jp.unit_price) FROM job_part jp
				                 JOIN repair_job r ON r.id = jp.job_id WHERE r.status <> 'CANCELLED'), 0)
				     - COALESCE((SELECT SUM(p.amount) FROM payment p
				                 JOIN repair_job r ON r.id = p.job_id WHERE r.status <> 'CANCELLED'), 0)
				FROM repair_job j WHERE j.status <> 'CANCELLED'
				""").query(BigDecimal.class).single();
	}

	public List<BrandCount> topBrands(int limit) {
		return jdbc.sql("""
				SELECT device_brand, COUNT(*) AS total FROM repair_job
				GROUP BY device_brand ORDER BY total DESC, device_brand LIMIT :limit
				""").param("limit", limit)
				.query((rs, n) -> new BrandCount(rs.getString(1), rs.getLong(2))).list();
	}
}
