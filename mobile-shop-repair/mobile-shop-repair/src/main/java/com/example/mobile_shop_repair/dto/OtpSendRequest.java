package com.example.mobile_shop_repair.dto;

/** Ask for a code on WhatsApp. purpose is BOOK or CANCEL. The name is optional and only labels the contact. */
public record OtpSendRequest(String phone, String purpose, String name) {
}
