package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A second-hand phone the shop has for sale (staff view, includes cost and IMEI). */
public record UsedPhone(
		Long id,
		String brand,
		String model,
		String storage,
		String color,
		String conditionGrade,
		Integer batteryHealth,
		String imei,
		String description,
		BigDecimal price,
		BigDecimal costPrice,
		BigDecimal soldPrice,
		String status,
		String buyerName,
		String buyerPhone,
		LocalDateTime soldAt,
		LocalDateTime createdAt) {
}
