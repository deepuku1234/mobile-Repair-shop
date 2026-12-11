package com.example.mobile_shop_repair.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.mobile_shop_repair.model.Appointment;

@Repository
public class AppointmentRepository {

	private static final String SELECT = """
			SELECT id, customer_name, phone, device_brand, device_model, issue,
			       appointment_date, slot_time, status, repair_job_id, estimated_price, created_at,
			       service_type, pickup_address, pickup_landmark, pickup_pincode,
			       pickup_lat, pickup_lng, pickup_accuracy_m
			FROM appointment
			""";

	private final JdbcClient jdbc;

	public AppointmentRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Appointment> findOn(LocalDate date) {
		return jdbc.sql(SELECT + " WHERE appointment_date = :d ORDER BY slot_time")
				.param("d", date).query(Appointment.class).list();
	}

	public List<Appointment> findFrom(LocalDate from) {
		return jdbc.sql(SELECT + " WHERE appointment_date >= :d ORDER BY appointment_date, slot_time")
				.param("d", from).query(Appointment.class).list();
	}

	public Optional<Appointment> findById(long id) {
		return jdbc.sql(SELECT + " WHERE id = :id").param("id", id)
				.query(Appointment.class).optional();
	}

	public long countActiveByPhone(String phoneKey, LocalDate from) {
		return jdbc.sql("""
				SELECT COUNT(*) FROM appointment
				WHERE phone_key = :k AND status = 'BOOKED' AND appointment_date >= :d
				""").param("k", phoneKey).param("d", from).query(Long.class).single();
	}

	public long insert(Appointment a, String phoneKey) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.sql("""
				INSERT INTO appointment (customer_name, phone, phone_key, device_brand, device_model,
				                         issue, appointment_date, slot_time, status, estimated_price,
				                         service_type, pickup_address, pickup_landmark, pickup_pincode,
				                         pickup_lat, pickup_lng, pickup_accuracy_m)
				VALUES (:cn, :ph, :pk, :br, :mo, :is, :d, :t, 'BOOKED', :ep, :st, :pa, :pl, :pp, :la, :ln, :ac)
				""")
				.param("cn", a.customerName()).param("ph", a.phone()).param("pk", phoneKey)
				.param("br", a.deviceBrand()).param("mo", a.deviceModel()).param("is", a.issue())
				.param("d", a.appointmentDate()).param("t", a.slotTime())
				.param("ep", a.estimatedPrice())
				.param("st", a.serviceType() == null ? Appointment.VISIT : a.serviceType())
				.param("pa", a.pickupAddress()).param("pl", a.pickupLandmark()).param("pp", a.pickupPincode())
				.param("la", a.pickupLat()).param("ln", a.pickupLng()).param("ac", a.pickupAccuracyM())
				.update(keys, "id");
		return keys.getKey().longValue();
	}

	public int updateStatus(long id, String status) {
		return jdbc.sql("UPDATE appointment SET status = :s WHERE id = :id")
				.param("s", status).param("id", id).update();
	}

	public void markArrived(long id, long repairJobId) {
		jdbc.sql("UPDATE appointment SET status = 'ARRIVED', repair_job_id = :j WHERE id = :id")
				.param("j", repairJobId).param("id", id).update();
	}
}
