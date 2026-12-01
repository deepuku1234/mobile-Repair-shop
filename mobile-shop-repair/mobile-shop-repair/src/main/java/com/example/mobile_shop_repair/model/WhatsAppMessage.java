package com.example.mobile_shop_repair.model;

import java.time.LocalDateTime;

/**
 * One WhatsApp message the app tried to send. Status is SENT when the provider accepted it and FAILED
 * otherwise. SENT does not prove delivery to the phone: that is only visible in the provider's dashboard.
 */
public record WhatsAppMessage(
		Long id,
		String provider,
		String template,
		String source,
		String phone,
		String status,
		int attempts,
		Integer httpStatus,
		String response,
		String error,
		LocalDateTime createdAt) {
}
