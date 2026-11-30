package com.example.mobile_shop_repair.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.config.BookingProperties;
import com.example.mobile_shop_repair.config.ShopProperties;
import com.example.mobile_shop_repair.config.WhatsAppProperties;
import com.example.mobile_shop_repair.model.ShopInfo;

/** Public (no login): the shop's name, contact details and opening hours for the website. */
@RestController
@RequestMapping("/api/public")
public class PublicShopController {

	private final ShopProperties shop;
	private final BookingProperties booking;
	private final WhatsAppProperties whatsApp;

	public PublicShopController(ShopProperties shop, BookingProperties booking, WhatsAppProperties whatsApp) {
		this.shop = shop;
		this.booking = booking;
		this.whatsApp = whatsApp;
	}

	@GetMapping("/shop-info")
	public ShopInfo info() {
		List<String> days = booking.days().stream().sorted().map(Enum::name).toList();
		return new ShopInfo(shop.name(), shop.tagline(), blankToNull(shop.phone()),
				international(shop.phone()), international(shop.whatsapp()), whatsApp.defaultCountryCode(),
				blankToNull(shop.address()), mapUrl(), booking.open(), booking.close(), days);
	}

	/** Only https links are passed on, so a mistyped setting can never become a script link. */
	private String mapUrl() {
		String url = shop.mapUrl() == null ? "" : shop.mapUrl().trim();
		if (url.startsWith("https://")) {
			return url;
		}
		String address = blankToNull(shop.address());
		return address == null ? null
				: "https://www.google.com/maps/search/?api=1&query=" + URLEncoder.encode(address, StandardCharsets.UTF_8);
	}

	/** "98765 43210" becomes "919876543210" (default country code added). Null if not usable. */
	private String international(String phone) {
		if (phone == null) {
			return null;
		}
		String digits = phone.replaceAll("\\D", "");
		if (digits.startsWith("00")) {
			digits = digits.substring(2);
		}
		else if (digits.length() == 11 && digits.startsWith("0")) {
			digits = digits.substring(1);
		}
		if (digits.length() == 10) {
			digits = whatsApp.defaultCountryCode() + digits;
		}
		return digits.length() >= 11 && digits.length() <= 15 ? digits : null;
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
