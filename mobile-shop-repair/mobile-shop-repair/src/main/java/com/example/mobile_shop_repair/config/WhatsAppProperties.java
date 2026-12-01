package com.example.mobile_shop_repair.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** WhatsApp notification settings (app.whatsapp.*). Supports AiSensy (default) and Meta Cloud API. */
@ConfigurationProperties(prefix = "app.whatsapp")
public record WhatsAppProperties(
		@DefaultValue("false") boolean enabled,
		/** "aisensy" or "meta". */
		@DefaultValue("aisensy") String provider,
		/** Overrides the provider's default API host; mainly useful for tests. */
		@DefaultValue("") String baseUrl,
		/** AiSensy API Campaign key. */
		@DefaultValue("") String apiKey,
		@DefaultValue("v21.0") String apiVersion,
		@DefaultValue("") String phoneNumberId,
		@DefaultValue("") String accessToken,
		/** Added in front of 10-digit numbers that have no country code. */
		@DefaultValue("91") String defaultCountryCode,
		@DefaultValue("en") String languageCode,
		/** AiSensy: API campaign name. Meta: approved template name. */
		@DefaultValue("appointment_confirmation") String confirmationTemplate,
		/** Leave blank to send no cancellation message. */
		@DefaultValue("appointment_cancelled") String cancellationTemplate,
		/**
		 * Values sent for {{1}}, {{2}}... of the confirmation template, in order.
		 * Allowed: name, date, time, id, device, issue. Empty list for a template with no variables.
		 */
		@DefaultValue({ "name", "date", "time", "id" }) List<String> confirmationParams,
		@DefaultValue({ "name", "date", "time" }) List<String> cancellationParams,
		/**
		 * Second-hand phone marketplace. Staff alert: WhatsApp number of the shop that should hear about
		 * new enquiries and sell requests, and the template with one variable {{1}} holding a short summary.
		 * Leave either blank to turn the alert off.
		 */
		@DefaultValue("") String staffPhone,
		@DefaultValue("") String staffAlertTemplate,
		/** Sent to a customer when the shop makes or changes an offer on their phone. Blank = off. */
		@DefaultValue("") String offerTemplate,
		/** Allowed: name, device, offer, asking, id. */
		@DefaultValue({ "name", "device", "offer", "id" }) List<String> offerParams,
		/** Total tries per message (1 = no retry). Only network errors, HTTP 429 and 5xx are retried. */
		@DefaultValue("3") int maxAttempts,
		/** Wait before the second try; doubles after each further failure. */
		@DefaultValue("1000") long retryDelayMs) {

	public boolean isAisensy() {
		return "aisensy".equalsIgnoreCase(provider);
	}

	public String effectiveBaseUrl() {
		if (!baseUrl.isBlank()) {
			return baseUrl;
		}
		return isAisensy() ? "https://backend.aisensy.com" : "https://graph.facebook.com";
	}

	/** True when switched on and the credentials for the chosen provider are present. */
	public boolean ready() {
		if (!enabled) {
			return false;
		}
		return isAisensy() ? !apiKey.isBlank() : !phoneNumberId.isBlank() && !accessToken.isBlank();
	}
}
