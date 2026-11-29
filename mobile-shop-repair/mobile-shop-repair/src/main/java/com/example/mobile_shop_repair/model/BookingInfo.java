package com.example.mobile_shop_repair.model;

import java.time.LocalDate;
import java.util.List;

/** Public description of when appointments can be booked. */
public record BookingInfo(String open, String close, int slotMinutes, List<String> days,
		LocalDate minDate, LocalDate maxDate, boolean whatsappNotifications) {
}
