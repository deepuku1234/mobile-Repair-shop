package com.example.mobile_shop_repair.model;

import java.time.LocalDateTime;

public record Customer(
		Long id,
		String name,
		String phone,
		String email,
		LocalDateTime createdAt,
		long jobCount) {
}
