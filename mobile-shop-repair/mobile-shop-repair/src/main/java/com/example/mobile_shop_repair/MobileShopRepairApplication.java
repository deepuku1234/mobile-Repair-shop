package com.example.mobile_shop_repair;

import java.time.ZoneId;
import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MobileShopRepairApplication {

	/** The shop's own time zone, used when APP_TIME_ZONE is not set. */
	static final String DEFAULT_TIME_ZONE = "Asia/Kolkata";

	public static void main(String[] args) {
		useShopTimeZone(System.getenv("APP_TIME_ZONE"));
		SpringApplication.run(MobileShopRepairApplication.class, args);
	}

	/**
	 * Runs the whole app on the shop's clock. Hosting servers (Render) run in UTC, which is 5.5 hours
	 * behind India: "today" and "now" would be wrong, so times that have already passed in the shop
	 * would still be offered for booking. Set APP_TIME_ZONE (e.g. "Asia/Dubai") for a shop elsewhere.
	 * Must run before Spring starts so every clock and database connection uses it.
	 */
	static void useShopTimeZone(String configured) {
		String zone = configured == null || configured.isBlank() ? DEFAULT_TIME_ZONE : configured.trim();
		TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(zone)));
	}

}
