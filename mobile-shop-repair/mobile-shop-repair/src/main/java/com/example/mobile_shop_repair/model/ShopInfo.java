package com.example.mobile_shop_repair.model;

import java.util.List;

/**
 * Public shop details for the website.
 * phoneLink and whatsapp are digits with the country code (e.g. "919876543210"), or null when not set.
 */
public record ShopInfo(
		String name,
		String tagline,
		String phone,
		String phoneLink,
		String whatsapp,
		String defaultCountryCode,
		String address,
		String mapUrl,
		String open,
		String close,
		List<String> days) {
}
