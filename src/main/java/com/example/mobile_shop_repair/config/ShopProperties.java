package com.example.mobile_shop_repair.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The shop's public details (app.shop.*), shown on the home page and used for the "Call" and
 * "Chat on WhatsApp" buttons. A blank phone or WhatsApp number hides that button.
 */
@ConfigurationProperties(prefix = "app.shop")
public record ShopProperties(
		@DefaultValue("Mobile Repair Shop") String name,
		@DefaultValue("Fast phone repairs and checked second-hand phones") String tagline,
		/** Number customers can call, as you want it shown, e.g. "+91 98765 43210". */
		@DefaultValue("") String phone,
		/** The shop's WhatsApp number customers should message. 10-digit numbers get the default country code. */
		@DefaultValue("") String whatsapp,
		@DefaultValue("") String address,
		/** Optional Google Maps link. If blank, the address is used for a map search. */
		@DefaultValue("") String mapUrl) {
}
