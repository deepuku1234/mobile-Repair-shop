package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.util.List;

/** What the public shop page may see: no IMEI, cost price or buyer details. */
public record PublicUsedPhone(
		Long id,
		String brand,
		String model,
		String storage,
		String color,
		String conditionGrade,
		Integer batteryHealth,
		String description,
		BigDecimal price,
		/** Ids to load from /api/public/photos/{id}, in display order. */
		List<Long> photoIds) {

	public PublicUsedPhone withPhotos(List<Long> ids) {
		return new PublicUsedPhone(id, brand, model, storage, color, conditionGrade, batteryHealth,
				description, price, ids);
	}
}
