package com.example.mobile_shop_repair.model;

/** Answer to "send me a code": when the next one can be requested and how long this one lasts. */
public record OtpSent(int resendSeconds, int expiresInSeconds) {
}
