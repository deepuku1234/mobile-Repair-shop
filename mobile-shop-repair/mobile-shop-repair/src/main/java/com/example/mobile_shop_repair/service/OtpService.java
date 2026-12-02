package com.example.mobile_shop_repair.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.mobile_shop_repair.config.OtpProperties;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ServiceUnavailableException;
import com.example.mobile_shop_repair.exception.TooManyRequestsException;
import com.example.mobile_shop_repair.model.OtpAttempt;
import com.example.mobile_shop_repair.model.OtpSent;
import com.example.mobile_shop_repair.model.OtpVerified;
import com.example.mobile_shop_repair.repository.OtpRepository;
import com.example.mobile_shop_repair.util.Validation;

/**
 * Proves that a visitor owns the phone number they typed, by sending a 6-digit code to it on WhatsApp.
 *
 * <p>Flow: {@link #send} creates and delivers a code; {@link #verify} checks it and returns a short-lived
 * signed token for that number and purpose; the booking or cancellation then carries the token and the
 * service checks it with {@link #requireVerified}. Nothing is enforced while {@code app.otp.required} is off.
 *
 * <p>What protects the codes:
 * <ul>
 * <li>Random 6 digits from a secure generator; only an HMAC of the code is stored, never the code.</li>
 * <li>A code expires, is single-use, and every try (even a flood of simultaneous ones) is counted before it
 *     is compared, so only a few guesses are possible.</li>
 * <li>A new code replaces older ones, a short wait applies between codes, and the number of codes per phone
 *     and per connection per hour is limited. The limits are kept in the database, not in memory.</li>
 * <li>Tokens are bound to one phone number and one purpose (BOOK or CANCEL) and cannot be forged or reused
 *     for another number.</li>
 * </ul>
 */
@Service
public class OtpService {

	public static final String BOOK = "BOOK";
	public static final String CANCEL = "CANCEL";

	private static final Logger log = LoggerFactory.getLogger(OtpService.class);
	private static final Set<String> PURPOSES = Set.of(BOOK, CANCEL);
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Pattern CODE_FORMAT = Pattern.compile("\\d{6}");
	private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder B64D = Base64.getUrlDecoder();
	private static final int HOUR = 3600;
	private static final int KEEP_SECONDS = 24 * HOUR;
	private static final int MAX_TOKEN_LENGTH = 300;

	private static final String NEEDS_VERIFICATION =
			"Please verify your mobile number with the code we send on WhatsApp.";
	private static final String VERIFICATION_EXPIRED =
			"Your phone verification has expired. Please ask for a new code.";
	private static final String CODE_GONE =
			"That code has expired or was already used. Please ask for a new code.";

	private final OtpProperties props;
	private final OtpRepository codes;
	private final WhatsAppService whatsApp;
	private final TransactionTemplate transaction;
	private final byte[] secret;

	public OtpService(OtpProperties props, OtpRepository codes, WhatsAppService whatsApp,
			PlatformTransactionManager transactionManager) {
		this.props = props;
		this.codes = codes;
		this.whatsApp = whatsApp;
		this.transaction = new TransactionTemplate(transactionManager);
		if (props.secret().isBlank()) {
			// Still safe, but codes and tokens stop working whenever the app restarts (they last minutes).
			byte[] random = new byte[32];
			RANDOM.nextBytes(random);
			this.secret = random;
			if (props.required()) {
				log.warn("app.otp.secret is not set: using a random key that changes on every restart. "
						+ "Set APP_OTP_SECRET to a long random value.");
			}
		}
		else {
			this.secret = props.secret().getBytes(StandardCharsets.UTF_8);
		}
		if (props.required() && !whatsApp.canSendOtp(props.template())) {
			log.warn("app.otp.required is on, but verification codes cannot be sent: WhatsApp must be enabled "
					+ "with an API key, and app.otp.template must name the OTP campaign. Bookings will be refused.");
		}
	}

	/** Whether visitors must verify their number before booking or cancelling. */
	public boolean isRequired() {
		return props.required();
	}

	/* ---------- step 1: send a code ---------- */

	/**
	 * Creates a code for this number and purpose and sends it on WhatsApp. Any earlier unused code for the
	 * same number and purpose stops working.
	 *
	 * @param clientKey the visitor's IP address, used for the per-connection limit
	 */
	public OtpSent send(String phone, String purposeInput, String name, String clientKey) {
		String purpose = purpose(purposeInput);
		String phoneKey = Validation.phoneKey(phone);
		if (whatsApp.toInternational(phone) == null) {
			throw new BadRequestException("Please enter a valid mobile number, with the country code if it is not "
					+ "an Indian number.");
		}
		boolean canSend = whatsApp.canSendOtp(props.template());
		if (!canSend && !props.logCodes()) {
			throw new ServiceUnavailableException("We cannot send verification codes right now. Please call the shop.");
		}
		String client = clientKey == null || clientKey.isBlank() ? "unknown" : shorten(clientKey.trim(), 64);

		String code = newCode();
		long id = transaction.execute(status -> reserve(phoneKey, purpose, client, code));
		try {
			if (canSend) {
				whatsApp.sendOtp(phone, name, code, props.template());
			}
			else {
				log.warn("LOCAL TESTING ONLY (app.otp.log-codes): the {} code for the number ending {} is {}",
						purpose, last4(phoneKey), code);
			}
		}
		catch (RuntimeException e) {
			// Our side failed (wrong key, campaign not live, WhatsApp down). Do not count it against the customer.
			codes.delete(id);
			throw new ServiceUnavailableException(
					"We could not send the code. Please try again in a moment, or call the shop.");
		}
		return new OtpSent(props.resendSeconds(), props.ttlSeconds());
	}

	/**
	 * Applies the limits and stores the new code, all while holding a lock on the phone number and the
	 * connection, so simultaneous requests are counted one after another.
	 */
	private long reserve(String phoneKey, String purpose, String client, String code) {
		codes.lock("phone", phoneKey);
		codes.lock("client", client);
		long wait = codes.cooldownSecondsLeft(phoneKey, purpose, props.resendSeconds());
		if (wait > 0) {
			throw new TooManyRequestsException("Please wait " + wait + " seconds before asking for another code.");
		}
		if (codes.countForPhoneSince(phoneKey, HOUR) >= props.maxPerPhonePerHour()) {
			throw new TooManyRequestsException(
					"Too many codes have been sent to this number. Please try again in an hour, or call the shop.");
		}
		if (codes.countForClientSince(client, HOUR) >= props.maxPerClientPerHour()) {
			throw new TooManyRequestsException(
					"Too many codes have been requested from this connection. Please try again later.");
		}
		codes.deleteOlderThan(KEEP_SECONDS);
		codes.invalidateLive(phoneKey, purpose);
		return codes.insert(phoneKey, purpose, hash(phoneKey, purpose, code), client, props.ttlSeconds());
	}

	/* ---------- step 2: check the code ---------- */

	/** Checks the code. A correct one is used up and gives a token for this number and purpose. */
	public OtpVerified verify(String phone, String purposeInput, String code) {
		String purpose = purpose(purposeInput);
		String phoneKey = Validation.phoneKey(phone);
		String entered = code == null ? "" : code.replaceAll("\\s", "");
		if (!CODE_FORMAT.matcher(entered).matches()) {
			// A typo in the format is not a guess, so it does not use up a try.
			throw new BadRequestException("Enter the 6-digit code from WhatsApp.");
		}
		OtpAttempt attempt = codes.takeAttempt(phoneKey, purpose, props.maxAttempts())
				.orElseThrow(() -> new BadRequestException(CODE_GONE));
		boolean correct = MessageDigest.isEqual(
				hash(phoneKey, purpose, entered).getBytes(StandardCharsets.UTF_8),
				attempt.codeHash().getBytes(StandardCharsets.UTF_8));
		if (!correct) {
			int left = props.maxAttempts() - attempt.attempts();
			if (left <= 0) {
				codes.markUsed(attempt.id());
				throw new BadRequestException(
						"That code is not correct, and there are no tries left. Please ask for a new code.");
			}
			throw new BadRequestException("That code is not correct. " + left + (left == 1 ? " try left." : " tries left."));
		}
		if (!codes.markUsed(attempt.id())) {
			throw new BadRequestException(CODE_GONE);
		}
		return new OtpVerified(issueToken(phoneKey, purpose), props.tokenSeconds());
	}

	/* ---------- step 3: the booking or cancellation proves it was verified ---------- */

	/**
	 * Does nothing while verification is switched off. Otherwise the token must be a valid one for this
	 * phone number and purpose, or the request is refused.
	 */
	public void requireVerified(String token, String phone, String purpose) {
		if (!props.required()) {
			return;
		}
		String phoneKey = Validation.phoneKey(phone);
		if (token == null || token.isBlank()) {
			throw new BadRequestException(NEEDS_VERIFICATION);
		}
		if (!tokenValid(token.trim(), phoneKey, purpose)) {
			throw new BadRequestException(VERIFICATION_EXPIRED);
		}
	}

	/** token = base64(payload) "." base64(HMAC(payload)), payload = v1|phone|purpose|expiry|nonce. */
	private String issueToken(String phoneKey, String purpose) {
		byte[] nonce = new byte[9];
		RANDOM.nextBytes(nonce);
		long expires = Instant.now().getEpochSecond() + props.tokenSeconds();
		String payload = "v1|" + phoneKey + "|" + purpose + "|" + expires + "|" + B64.encodeToString(nonce);
		return B64.encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + "."
				+ B64.encodeToString(hmac("token|" + payload));
	}

	private boolean tokenValid(String token, String phoneKey, String purpose) {
		try {
			int dot = token.indexOf('.');
			if (dot < 1 || token.length() > MAX_TOKEN_LENGTH) {
				return false;
			}
			String payload = new String(B64D.decode(token.substring(0, dot)), StandardCharsets.UTF_8);
			byte[] signature = B64D.decode(token.substring(dot + 1));
			if (!MessageDigest.isEqual(hmac("token|" + payload), signature)) {
				return false;
			}
			String[] parts = payload.split("\\|", -1);
			return parts.length == 5 && "v1".equals(parts[0]) && parts[1].equals(phoneKey)
					&& parts[2].equals(purpose) && Long.parseLong(parts[3]) > Instant.now().getEpochSecond();
		}
		catch (IllegalArgumentException e) {
			return false; // not valid base64 or not a number
		}
	}

	/* ---------- helpers ---------- */

	private static String purpose(String input) {
		String p = input == null ? "" : input.trim().toUpperCase();
		if (!PURPOSES.contains(p)) {
			throw new BadRequestException("purpose must be " + BOOK + " or " + CANCEL);
		}
		return p;
	}

	private static String newCode() {
		return String.format("%06d", RANDOM.nextInt(1_000_000));
	}

	/** Keyed hash of a code, tied to the number and purpose so a hash cannot be moved to another row. */
	private String hash(String phoneKey, String purpose, String code) {
		return HexFormat.of().formatHex(hmac("code|" + phoneKey + "|" + purpose + "|" + code));
	}

	private byte[] hmac(String message) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret, "HmacSHA256"));
			return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("HMAC-SHA256 is not available", e);
		}
	}

	private static String last4(String digits) {
		return digits.substring(Math.max(0, digits.length() - 4));
	}

	private static String shorten(String text, int max) {
		return text.length() <= max ? text : text.substring(0, max);
	}
}
