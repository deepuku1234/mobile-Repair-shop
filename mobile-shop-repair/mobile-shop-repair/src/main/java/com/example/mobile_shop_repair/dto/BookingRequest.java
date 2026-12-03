package com.example.mobile_shop_repair.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A customer booking. otpToken is the proof from /api/public/otp/verify that the number belongs to them;
 * it is only checked while app.otp.required is on.
 *
 * serviceType is VISIT (the customer brings the phone; the default when missing) or PICKUP (the shop
 * collects it). A pickup needs pickupAddress and a 6-digit pickupPincode; pickupLandmark is optional.
 */
public record BookingRequest(String customerName, String phone, String deviceBrand, String deviceModel,
		String issue, LocalDate date, LocalTime time, String otpToken,
		String serviceType, String pickupAddress, String pickupLandmark, String pickupPincode) {

	/** A shop-visit booking without a verification token (used while verification is off, and by tests). */
	public BookingRequest(String customerName, String phone, String deviceBrand, String deviceModel,
			String issue, LocalDate date, LocalTime time) {
		this(customerName, phone, deviceBrand, deviceModel, issue, date, time, null, null, null, null, null);
	}
}
