package com.example.mobile_shop_repair.dto;

/** Cancel a booking. otpToken proves the number belongs to the customer; only checked while app.otp.required is on. */
public record CancelBookingRequest(Long id, String phone, String otpToken) {

	public CancelBookingRequest(Long id, String phone) {
		this(id, phone, null);
	}
}
