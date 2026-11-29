package com.example.mobile_shop_repair.config;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Opening hours and rules for customer appointments (app.booking.*). */
@ConfigurationProperties(prefix = "app.booking")
public record BookingProperties(
		@DefaultValue("09:00") String open,
		@DefaultValue("18:00") String close,
		@DefaultValue("30") int slotMinutes,
		@DefaultValue("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY") Set<DayOfWeek> days,
		@DefaultValue("30") int maxDaysAhead,
		@DefaultValue("3") int maxActivePerPhone) {

	public LocalTime openTime() {
		return LocalTime.parse(open);
	}

	public LocalTime closeTime() {
		return LocalTime.parse(close);
	}
}
