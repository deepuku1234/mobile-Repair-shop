package com.example.mobile_shop_repair.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record BookingRequest(String customerName, String phone, String deviceBrand, String deviceModel,
		String issue, LocalDate date, LocalTime time) {
}
