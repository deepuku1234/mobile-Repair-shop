package com.example.mobile_shop_repair.model;

/** Answer to a correct code: a signed token to send with the booking or cancellation. */
public record OtpVerified(String token, int expiresInSeconds) {
}
