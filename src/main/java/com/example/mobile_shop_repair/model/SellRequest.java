package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A customer offering their phone to the shop. */
public record SellRequest(
		Long id,
		String name,
		String phone,
		String brand,
		String model,
		String storage,
		String conditionGrade,
		String imei,
		String description,
		BigDecimal askingPrice,
		BigDecimal offerPrice,
		String status,
		String staffNote,
		Long usedPhoneId,
		LocalDateTime createdAt) {
}
