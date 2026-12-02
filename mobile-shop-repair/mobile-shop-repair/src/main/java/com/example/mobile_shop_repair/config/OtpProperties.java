package com.example.mobile_shop_repair.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * WhatsApp verification codes (app.otp.*). When {@code required} is on, a visitor must enter a code
 * sent to their number before an appointment can be booked or cancelled.
 */
@ConfigurationProperties(prefix = "app.otp")
public record OtpProperties(
		/** Turn on once the OTP campaign is live in AiSensy. Off: booking and cancelling work as before. */
		@DefaultValue("false") boolean required,
		/** AiSensy API campaign (or Meta template) that sends the code. Needs the code as {{1}} and a copy-code button. */
		@DefaultValue("") String template,
		/** Secret key for hashing codes and signing tokens. Set a long random value in production. */
		@DefaultValue("") String secret,
		/** How long a code can be used. The shown template text says 5 minutes, so keep it at 300. */
		@DefaultValue("300") int ttlSeconds,
		/** Wrong tries before a code stops working. */
		@DefaultValue("5") int maxAttempts,
		/** Minimum wait before another code can be requested for the same number. */
		@DefaultValue("30") int resendSeconds,
		/** Codes that may be sent to one phone number per hour. */
		@DefaultValue("5") int maxPerPhonePerHour,
		/** Codes that may be requested from one internet connection (IP address) per hour. */
		@DefaultValue("20") int maxPerClientPerHour,
		/** How long a verified number stays verified for booking or cancelling. */
		@DefaultValue("900") int tokenSeconds,
		/** Local testing only: write codes to the log when WhatsApp is off. Never switch on in production. */
		@DefaultValue("false") boolean logCodes) {
}
