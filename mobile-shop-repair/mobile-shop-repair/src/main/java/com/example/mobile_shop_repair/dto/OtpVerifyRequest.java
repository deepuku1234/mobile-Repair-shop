package com.example.mobile_shop_repair.dto;

/** The 6-digit code the person received. Must use the same phone and purpose it was requested with. */
public record OtpVerifyRequest(String phone, String purpose, String code) {
}
