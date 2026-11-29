package com.example.mobile_shop_repair.util;

import java.math.BigDecimal;

import com.example.mobile_shop_repair.exception.BadRequestException;

/** Small input validation helpers shared by the services. */
public final class Validation {

	private Validation() {
	}

	public static String required(String value, String field, int max) {
		if (value == null || value.isBlank()) {
			throw new BadRequestException(field + " is required");
		}
		return optional(value, field, max);
	}

	/** Returns the trimmed value, or null when blank. */
	public static String optional(String value, String field, int max) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String trimmed = value.trim();
		if (trimmed.length() > max) {
			throw new BadRequestException(field + " must be at most " + max + " characters");
		}
		return trimmed;
	}

	/** Treats null as zero and rejects negative amounts. */
	public static BigDecimal money(BigDecimal value, String field) {
		if (value == null) {
			return BigDecimal.ZERO;
		}
		if (value.signum() < 0) {
			throw new BadRequestException(field + " cannot be negative");
		}
		return value;
	}
}
