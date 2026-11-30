package com.example.mobile_shop_repair.model;

import java.time.LocalDateTime;

/** A customer's interest in a listed phone. phoneTitle is "brand model" of the listing. */
public record BuyEnquiry(
		Long id,
		Long usedPhoneId,
		String phoneTitle,
		String name,
		String phone,
		String message,
		String status,
		LocalDateTime createdAt) {
}
