package com.example.mobile_shop_repair.model;

/** A try at entering a code: the stored hash to compare with, and how many tries this code has now had. */
public record OtpAttempt(long id, String codeHash, int attempts) {
}
