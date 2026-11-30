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

	/** Requires a price greater than zero (and at most 99,999,999.99, the column limit). */
	public static BigDecimal positiveMoney(BigDecimal value, String field) {
		if (value == null || value.signum() <= 0) {
			throw new BadRequestException(field + " must be greater than zero");
		}
		if (value.compareTo(new BigDecimal("99999999.99")) > 0) {
			throw new BadRequestException(field + " is too large");
		}
		return value;
	}

	/**
	 * Normalised phone number used to match records: digits only, last 10 digits so that
	 * "+91 98000 11111" and "98000 11111" are the same number.
	 */
	public static String phoneKey(String phone) {
		String digits = phone == null ? "" : phone.replaceAll("\\D", "");
		if (digits.length() < 7 || digits.length() > 15 || !phone.matches("[0-9+()\\-\\s]{7,30}")) {
			throw new BadRequestException("Please enter a valid phone number");
		}
		return digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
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
