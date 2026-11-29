package com.example.mobile_shop_repair.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.RepairJob;

@Repository
public class RepairJobRepository {

	private static final String SELECT = """
			SELECT id, customer_id, customer_name, phone, device_brand, device_model, imei, issue,
			       status, assigned_to, estimated_cost, labor_charge, created_at
			FROM repair_job
			""";

	private final JdbcClient jdbc;

	public RepairJobRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<RepairJob> findAll(String status, String search, Long customerId) {
		String s = search == null ? "" : search.trim().toLowerCase();
		String st = status == null ? "" : status.trim().toUpperCase();
		return jdbc.sql(SELECT + """
				WHERE (:status = '' OR status = :status)
				  AND (:cid = 0 OR customer_id = :cid)
				  AND (:q = '' OR LOWER(customer_name) LIKE :like
				       OR LOWER(phone) LIKE :like
				       OR LOWER(device_model) LIKE :like
				       OR LOWER(COALESCE(imei, '')) LIKE :like)
				ORDER BY id DESC
				""")
				.param("status", st)
				.param("cid", customerId == null ? 0L : customerId)
				.param("q", s)
				.param("like", "%" + s + "%")
				.query(RepairJob.class)
				.list();
	}

	public Optional<RepairJob> findById(long id) {
		return jdbc.sql(SELECT + " WHERE id = :id").param("id", id)
				.query(RepairJob.class).optional();
	}

	public long insert(RepairJob j) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("""
				INSERT INTO repair_job
				  (customer_id, customer_name, phone, device_brand, device_model, imei, issue,
				   status, assigned_to, estimated_cost, labor_charge)
				VALUES (:cid, :cn, :ph, :br, :mo, :imei, :is, :st, :as, :cost, :labor)
				""")
				.param("cid", j.customerId())
				.param("cn", j.customerName())
				.param("ph", j.phone())
				.param("br", j.deviceBrand())
				.param("mo", j.deviceModel())
				.param("imei", j.imei())
				.param("is", j.issue())
				.param("st", j.status())
				.param("as", j.assignedTo())
				.param("cost", j.estimatedCost())
				.param("labor", j.laborCharge())
				.update(keys, "id");
		return keys.getKey().longValue();
	}

	public int update(long id, RepairJob j) {
		return jdbc.sql("""
				UPDATE repair_job SET customer_id = :cid, customer_name = :cn, phone = :ph,
				  device_brand = :br, device_model = :mo, imei = :imei, issue = :is, status = :st,
				  assigned_to = :as, estimated_cost = :cost, labor_charge = :labor
				WHERE id = :id
				""")
				.param("id", id)
				.param("cid", j.customerId())
				.param("cn", j.customerName())
				.param("ph", j.phone())
				.param("br", j.deviceBrand())
				.param("mo", j.deviceModel())
				.param("imei", j.imei())
				.param("is", j.issue())
				.param("st", j.status())
				.param("as", j.assignedTo())
				.param("cost", j.estimatedCost())
				.param("labor", j.laborCharge())
				.update();
	}

	public int updateStatus(long id, String status) {
		return jdbc.sql("UPDATE repair_job SET status = :st WHERE id = :id")
				.param("st", status).param("id", id).update();
	}

	public int delete(long id) {
		return jdbc.sql("DELETE FROM repair_job WHERE id = :id").param("id", id).update();
	}

	public Map<String, Long> countByStatus() {
		Map<String, Long> counts = new LinkedHashMap<>();
		jdbc.sql("SELECT status, COUNT(*) FROM repair_job GROUP BY status")
				.query((rs, n) -> counts.put(rs.getString(1), rs.getLong(2))).list();
		return counts;
	}
}
