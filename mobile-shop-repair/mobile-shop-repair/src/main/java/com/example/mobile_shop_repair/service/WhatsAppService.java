package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.example.mobile_shop_repair.config.WhatsAppProperties;
import com.example.mobile_shop_repair.model.Appointment;
import com.example.mobile_shop_repair.model.BuyEnquiry;
import com.example.mobile_shop_repair.model.SellRequest;
import com.example.mobile_shop_repair.model.WhatsAppMessage;
import com.example.mobile_shop_repair.repository.WhatsAppMessageRepository;

import jakarta.annotation.PreDestroy;

/**
 * Sends WhatsApp notifications through AiSensy API campaigns (default) or the Meta Cloud API.
 * Sending runs in the background and never throws, so a WhatsApp problem cannot break a booking.
 */
@Service
public class WhatsAppService {

	private static final Logger log = LoggerFactory.getLogger(WhatsAppService.class);
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale.ENGLISH);
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
	private static final String AISENSY_PATH = "/campaign/t1/api/v2";

	private final WhatsAppProperties props;
	private final WhatsAppMessageRepository messages;
	private final RestClient client;
	private final ExecutorService executor = Executors.newFixedThreadPool(2);

	public WhatsAppService(WhatsAppProperties props, WhatsAppMessageRepository messages) {
		this.props = props;
		this.messages = messages;
		HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
		factory.setReadTimeout(Duration.ofSeconds(10));
		this.client = RestClient.builder().baseUrl(props.effectiveBaseUrl()).requestFactory(factory).build();
		if (props.enabled() && !props.ready()) {
			log.warn("app.whatsapp.enabled is true but the {} credentials are missing; messages will not be sent",
					props.provider());
		}
	}

	public boolean isEnabled() {
		return props.ready();
	}

	/** Sends the values listed in app.whatsapp.confirmation-params, in that order. */
	public void sendAppointmentConfirmed(Appointment a) {
		try {
			send(a.phone(), a.customerName(), props.confirmationTemplate(), values(a, props.confirmationParams()));
		}
		catch (RuntimeException e) {
			log.warn("WhatsApp confirmation not sent: {}", e.getMessage());
		}
	}

	/** Sends the values listed in app.whatsapp.cancellation-params. Does nothing if no template is set. */
	public void sendAppointmentCancelled(Appointment a) {
		try {
			send(a.phone(), a.customerName(), props.cancellationTemplate(), values(a, props.cancellationParams()));
		}
		catch (RuntimeException e) {
			log.warn("WhatsApp cancellation not sent: {}", e.getMessage());
		}
	}

	/** The pickup address as one line. A pickup with only a saved location has no typed address. */
	static String addressText(Appointment a) {
		StringBuilder text = new StringBuilder();
		if (a.pickupAddress() != null) {
			text.append(a.pickupAddress());
		}
		if (a.pickupLandmark() != null) {
			text.append(text.isEmpty() ? "" : ", ").append("near ").append(a.pickupLandmark());
		}
		if (a.pickupPincode() != null) {
			text.append(text.isEmpty() ? "" : " - ").append(a.pickupPincode());
		}
		return text.isEmpty() ? "Shared location (see map link)" : text.toString();
	}

	/**
	 * A Google Maps link to the pickup: the exact pin when the customer shared one, otherwise a search for
	 * the typed address. A shop visit has nothing to link to ("-": WhatsApp rejects empty values).
	 */
	static String mapLink(Appointment a) {
		if (!a.isPickup()) {
			return "-";
		}
		String query = a.pickupLat() != null && a.pickupLng() != null
				? a.pickupLat().toPlainString() + "," + a.pickupLng().toPlainString()
				: java.net.URLEncoder.encode(a.pickupAddress() + " " + a.pickupPincode(),
						java.nio.charset.StandardCharsets.UTF_8);
		return "https://www.google.com/maps/search/?api=1&query=" + query;
	}

	private List<String> values(Appointment a, List<String> names) {
		return names.stream().map(String::trim).filter(n -> !n.isEmpty()).map(n -> switch (n.toLowerCase(Locale.ROOT)) {
			case "name" -> a.customerName();
			case "date" -> a.appointmentDate().format(DATE_FORMAT);
			case "time" -> a.slotTime().format(TIME_FORMAT);
			case "id" -> String.valueOf(a.id());
			case "device" -> a.deviceBrand() + " " + a.deviceModel();
			case "issue" -> a.issue();
			case "service" -> a.isPickup() ? "Pickup" : "Shop visit";
			// WhatsApp rejects empty template values, so a shop visit sends "-" instead of a blank address.
			case "address" -> a.isPickup() ? addressText(a) : "-";
			case "maplink" -> mapLink(a);
			default -> throw new IllegalArgumentException("Unknown WhatsApp parameter '" + n
					+ "'. Use name, date, time, id, device, issue, service, address or maplink");
		}).toList();
	}

	/* ---------- second-hand phone marketplace ---------- */

	/** Tells the shop a customer wants to buy a listed phone. Does nothing unless the alert is configured. */
	public void sendStaffEnquiryAlert(BuyEnquiry e) {
		staffAlert("Phone enquiry #" + e.id() + ": " + e.phoneTitle() + ". From " + e.name() + ", " + e.phone()
				+ (e.message() == null ? "" : ". Message: " + e.message()));
	}

	/** Tells the shop a customer wants to sell a phone. Does nothing unless the alert is configured. */
	public void sendStaffSellRequestAlert(SellRequest r) {
		staffAlert("Sell request #" + r.id() + ": " + r.brand() + " " + r.model() + ", asking "
				+ plain(r.askingPrice()) + ". From " + r.name() + ", " + r.phone());
	}

	/** Tells the customer the shop made (or changed) an offer. Does nothing if no offer template is set. */
	public void sendOfferMade(SellRequest r) {
		try {
			send(r.phone(), r.name(), props.offerTemplate(), offerValues(r, props.offerParams()),
					"Sell phone offer");
		}
		catch (RuntimeException e) {
			log.warn("WhatsApp offer message not sent: {}", e.getMessage());
		}
	}

	/* ---------- verification codes ---------- */

	/** True when a verification code can be sent: WhatsApp is switched on and the code campaign is named. */
	public boolean canSendOtp(String campaign) {
		return props.ready() && campaign != null && !campaign.isBlank();
	}

	/**
	 * Sends a verification code and waits for the provider's answer, so the caller knows straight away if it
	 * was refused (a wrong key or campaign, for example) and can tell the person. Unlike the other messages
	 * this one is not sent in the background and is not retried: a code is only useful for a few minutes, and
	 * the person can tap "Resend". The code is never logged, and never written to the message record.
	 *
	 * <p>The campaign must use an Authentication template with a copy-code button. Such a template needs the
	 * code twice: as the message variable {{1}} and as the button's parameter. The request below is the shape
	 * AiSensy's "Test Campaign" produces for it.
	 *
	 * @throws IllegalStateException if the provider did not accept the message
	 */
	public void sendOtp(String phone, String userName, String code, String campaign) {
		String to = toInternational(phone);
		if (to == null) {
			throw new IllegalArgumentException("The phone number is not usable");
		}
		Integer httpStatus = null;
		String body = null;
		String error = null;
		boolean accepted = false;
		try {
			ResponseEntity<String> res = props.isAisensy()
					? otpViaAisensy(to, userName, code, campaign)
					: otpViaMeta(to, code, campaign);
			httpStatus = res.getStatusCode().value();
			body = res.getBody();
			accepted = !providerRejected(body);
			if (!accepted) {
				error = "The provider answered OK but reported a failure";
			}
		}
		catch (RestClientResponseException e) {
			httpStatus = e.getStatusCode().value();
			body = e.getResponseBodyAsString();
			error = "HTTP " + httpStatus;
		}
		catch (Exception e) {
			error = e.getClass().getSimpleName() + ": " + e.getMessage();
		}
		record(new WhatsAppMessage(null, props.provider(), campaign, "OTP", to, accepted ? "SENT" : "FAILED",
				1, httpStatus, shorten(body, 1000), shorten(error, 500), null));
		if (accepted) {
			log.info("WhatsApp verification code accepted by {} for number ending {}", props.provider(), last4(to));
			return;
		}
		log.warn("WhatsApp verification code via {} to number ending {} FAILED: {} {}",
				props.provider(), last4(to), error, shorten(body, 200));
		throw new IllegalStateException(error);
	}

	/** {"type":"text","text":"123456"} with the keys always in this order (Map.of would shuffle them per run). */
	private static Map<String, Object> textParameter(String value) {
		Map<String, Object> parameter = new LinkedHashMap<>();
		parameter.put("type", "text");
		parameter.put("text", value);
		return parameter;
	}

	private ResponseEntity<String> otpViaAisensy(String to, String userName, String code, String campaign) {
		Map<String, Object> button = new LinkedHashMap<>();
		button.put("type", "button");
		button.put("sub_type", "url");
		button.put("index", 0);
		button.put("parameters", List.of(textParameter(code)));

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("apiKey", props.apiKey());
		body.put("campaignName", campaign);
		body.put("destination", "+" + to);
		body.put("userName", userName == null || userName.isBlank() ? "Customer" : shorten(userName.trim(), 100));
		body.put("templateParams", List.of(code));
		body.put("source", "OTP");
		body.put("media", Map.of());
		body.put("buttons", List.of(button));
		body.put("carouselCards", List.of());
		body.put("location", Map.of());
		body.put("attributes", Map.of());
		body.put("paramsFallbackValue", Map.of("FirstName", "user"));
		return client.post()
				.uri(AISENSY_PATH)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.toEntity(String.class);
	}

	private ResponseEntity<String> otpViaMeta(String to, String code, String template) {
		Map<String, Object> bodyComponent = new LinkedHashMap<>();
		bodyComponent.put("type", "body");
		bodyComponent.put("parameters", List.of(textParameter(code)));
		Map<String, Object> buttonComponent = new LinkedHashMap<>();
		buttonComponent.put("type", "button");
		buttonComponent.put("sub_type", "url");
		buttonComponent.put("index", "0");
		buttonComponent.put("parameters", List.of(textParameter(code)));
		Map<String, Object> templateBody = new LinkedHashMap<>();
		templateBody.put("name", template);
		templateBody.put("language", Map.of("code", props.languageCode()));
		templateBody.put("components", List.of(bodyComponent, buttonComponent));
		return client.post()
				.uri("/{version}/{id}/messages", props.apiVersion(), props.phoneNumberId())
				.header("Authorization", "Bearer " + props.accessToken())
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of(
						"messaging_product", "whatsapp",
						"to", to,
						"type", "template",
						"template", templateBody))
				.retrieve()
				.toEntity(String.class);
	}

	private void staffAlert(String summary) {
		if (props.staffPhone().isBlank()) {
			return;
		}
		try {
			// WhatsApp template variables cannot contain line breaks or long runs of spaces.
			String oneLine = summary.replaceAll("\\s+", " ").trim();
			send(props.staffPhone(), "Shop", props.staffAlertTemplate(), List.of(oneLine), "Marketplace alert");
		}
		catch (RuntimeException e) {
			log.warn("WhatsApp staff alert not sent: {}", e.getMessage());
		}
	}

	private List<String> offerValues(SellRequest r, List<String> names) {
		return names.stream().map(String::trim).filter(n -> !n.isEmpty()).map(n -> switch (n.toLowerCase(Locale.ROOT)) {
			case "name" -> r.name();
			case "device" -> r.brand() + " " + r.model();
			case "offer" -> plain(r.offerPrice());
			case "asking" -> plain(r.askingPrice());
			case "id" -> String.valueOf(r.id());
			default -> throw new IllegalArgumentException("Unknown WhatsApp parameter '" + n
					+ "'. Use name, device, offer, asking or id");
		}).toList();
	}

	private static String plain(BigDecimal amount) {
		return amount == null ? "" : amount.stripTrailingZeros().toPlainString();
	}

	private void send(String phone, String userName, String template, List<String> params) {
		send(phone, userName, template, params, "Appointment booking");
	}

	private void send(String phone, String userName, String template, List<String> params, String source) {
		if (template == null || template.isBlank()) {
			log.debug("WhatsApp: no template/campaign configured for this message; skipping");
			return;
		}
		String to = toInternational(phone);
		if (to == null) {
			log.warn("WhatsApp: skipping message, phone number is not usable");
			return;
		}
		if (!props.ready()) {
			log.info("WhatsApp is not enabled; would send '{}' to number ending {}", template, last4(to));
			return;
		}
		executor.execute(() -> deliver(to, userName, template, params, source));
	}

	/**
	 * Calls the provider, retrying temporary failures, and records the outcome. "SENT" means the provider
	 * accepted the request; whether the phone received it can only be seen in the provider's dashboard.
	 */
	private void deliver(String to, String userName, String template, List<String> params, String source) {
		int maxAttempts = Math.max(1, props.maxAttempts());
		long delay = Math.max(0, props.retryDelayMs());
		int attempts = 0;
		Integer httpStatus = null;
		String body = null;
		String error = null;
		boolean accepted = false;
		while (attempts < maxAttempts) {
			attempts++;
			boolean retryable;
			try {
				ResponseEntity<String> res = props.isAisensy()
						? sendViaAisensy(to, userName, template, params, source)
						: sendViaMeta(to, template, params);
				httpStatus = res.getStatusCode().value();
				body = res.getBody();
				accepted = !providerRejected(body);
				error = accepted ? null : "The provider answered OK but reported a failure";
				retryable = false;
			}
			catch (RestClientResponseException e) {
				httpStatus = e.getStatusCode().value();
				body = e.getResponseBodyAsString();
				error = "HTTP " + httpStatus;
				// A 4xx (bad key, unknown campaign, bad number) will not fix itself, so do not retry it.
				retryable = httpStatus >= 500 || httpStatus == 429;
			}
			catch (Exception e) {
				httpStatus = null;
				body = null;
				error = e.getClass().getSimpleName() + ": " + e.getMessage();
				retryable = true;
			}
			if (accepted || !retryable || attempts >= maxAttempts) {
				break;
			}
			try {
				Thread.sleep(delay * (1L << (attempts - 1)));
			}
			catch (InterruptedException ie) {
				Thread.currentThread().interrupt();
				break;
			}
		}
		if (accepted) {
			log.info("WhatsApp '{}' accepted by {} for number ending {} (attempt {}): {}",
					template, props.provider(), last4(to), attempts, shorten(body, 200));
		}
		else {
			log.warn("WhatsApp '{}' via {} to number ending {} FAILED after {} attempt(s): {} {}",
					template, props.provider(), last4(to), attempts, error, shorten(body, 200));
		}
		record(new WhatsAppMessage(null, props.provider(), template, source, to, accepted ? "SENT" : "FAILED",
				attempts, httpStatus, shorten(body, 1000), shorten(error, 500), null));
	}

	private void record(WhatsAppMessage message) {
		try {
			messages.insert(message);
		}
		catch (RuntimeException e) {
			log.warn("Could not store the WhatsApp message record: {}", e.getMessage());
		}
	}

	/** Some providers answer HTTP 200 with a body that says the request failed. */
	private static boolean providerRejected(String body) {
		return body != null && body.matches("(?is).*\"success\"\\s*:\\s*\"?false\"?.*");
	}

	private static String shorten(String text, int max) {
		if (text == null) {
			return null;
		}
		return text.length() <= max ? text : text.substring(0, max);
	}

	private ResponseEntity<String> sendViaAisensy(String to, String userName, String campaign, List<String> params,
			String source) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("apiKey", props.apiKey());
		body.put("campaignName", campaign);
		body.put("destination", "+" + to);
		body.put("userName", userName);
		body.put("source", source);
		if (!params.isEmpty()) {
			body.put("templateParams", params);
		}
		return client.post()
				.uri(AISENSY_PATH)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.toEntity(String.class);
	}

	private ResponseEntity<String> sendViaMeta(String to, String template, List<String> params) {
		List<Map<String, String>> parameters = params.stream()
				.map(p -> Map.of("type", "text", "text", p)).toList();
		Map<String, Object> templateBody = new LinkedHashMap<>();
		templateBody.put("name", template);
		templateBody.put("language", Map.of("code", props.languageCode()));
		if (!parameters.isEmpty()) {
			templateBody.put("components", List.of(Map.of("type", "body", "parameters", parameters)));
		}
		return client.post()
				.uri("/{version}/{id}/messages", props.apiVersion(), props.phoneNumberId())
				.header("Authorization", "Bearer " + props.accessToken())
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of(
						"messaging_product", "whatsapp",
						"to", to,
						"type", "template",
						"template", templateBody))
				.retrieve()
				.toEntity(String.class);
	}

	/** Digits only with a country code, e.g. "98765 43210" becomes "919876543210". Null if unusable. */
	String toInternational(String phone) {
		if (phone == null) {
			return null;
		}
		String digits = phone.replaceAll("\\D", "");
		if (digits.startsWith("00")) {
			digits = digits.substring(2);
		}
		if (digits.length() == 10) {
			digits = props.defaultCountryCode() + digits;
		}
		return digits.length() >= 11 && digits.length() <= 15 ? digits : null;
	}

	private String last4(String digits) {
		return digits.substring(Math.max(0, digits.length() - 4));
	}

	@PreDestroy
	void shutdown() {
		executor.shutdown();
	}
}
