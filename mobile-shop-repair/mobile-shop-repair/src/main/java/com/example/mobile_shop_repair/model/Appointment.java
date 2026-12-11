package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record Appointment(
		Long id,
		String customerName,
		String phone,
		String deviceBrand,
		String deviceModel,
		String issue,
		LocalDate appointmentDate,
		LocalTime slotTime,
		String status,
		Long repairJobId,
		/** Price from the repair price list when the customer booked; null if the device or issue is not listed. */
		BigDecimal estimatedPrice,
		LocalDateTime createdAt,
		/** VISIT: the customer brings the phone in. PICKUP: the shop collects it from the address below. */
		String serviceType,
		/** Pickup only (null for a shop visit). */
		String pickupAddress,
		String pickupLandmark,
		String pickupPincode,
		/** Pickup only, optional: the exact spot from the customer's phone, and how close it said it was (metres). */
		BigDecimal pickupLat,
		BigDecimal pickupLng,
		Integer pickupAccuracyM) {

	public static final String VISIT = "VISIT";
	public static final String PICKUP = "PICKUP";

	public boolean isPickup() {
		return PICKUP.equals(serviceType);
	}
}
