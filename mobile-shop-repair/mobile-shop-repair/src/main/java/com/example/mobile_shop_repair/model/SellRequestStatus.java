package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;

/** What a customer sees when checking on their own sell request (no internal notes). */
public record SellRequestStatus(
		Long id,
		String brand,
		String model,
		BigDecimal askingPrice,
		BigDecimal offerPrice,
		String status) {
}
