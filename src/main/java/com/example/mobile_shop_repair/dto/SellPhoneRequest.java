package com.example.mobile_shop_repair.dto;

import java.math.BigDecimal;

/** Public form: a customer offering a phone to the shop. */
public record SellPhoneRequest(String name, String phone, String brand, String model, String storage,
		String conditionGrade, String imei, String description, BigDecimal askingPrice) {
}
