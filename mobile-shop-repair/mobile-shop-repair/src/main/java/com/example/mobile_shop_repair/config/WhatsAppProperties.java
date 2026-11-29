package com.example.mobile_shop_repair.config;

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
		@DefaultValue("appointment_cancelled") String cancellationTemplate) {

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
