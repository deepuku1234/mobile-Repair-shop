package com.example.mobile_shop_repair.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record Appointment(
		Long id,
		String customerName,
		String phone,
		String deviceBrand,
		String deviceModel,
		String issue,
		LocalDate appointmentDate,
		LocalTime slotTime,
		String status,
		Long repairJobId,
		LocalDateTime createdAt) {
}
