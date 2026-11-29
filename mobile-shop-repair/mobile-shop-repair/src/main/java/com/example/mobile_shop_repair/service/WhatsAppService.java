package com.example.mobile_shop_repair.service;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.example.mobile_shop_repair.config.WhatsAppProperties;
import com.example.mobile_shop_repair.model.Appointment;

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
	private final RestClient client;
	private final ExecutorService executor = Executors.newFixedThreadPool(2);

	public WhatsAppService(WhatsAppProperties props) {
		this.props = props;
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

	/** Template/campaign parameters: 1 name, 2 date, 3 time, 4 booking number. */
	public void sendAppointmentConfirmed(Appointment a) {
		send(a.phone(), a.customerName(), props.confirmationTemplate(), List.of(
				a.customerName(),
				a.appointmentDate().format(DATE_FORMAT),
				a.slotTime().format(TIME_FORMAT),
				String.valueOf(a.id())));
	}

	/** Template/campaign parameters: 1 name, 2 date, 3 time. */
	public void sendAppointmentCancelled(Appointment a) {
		send(a.phone(), a.customerName(), props.cancellationTemplate(), List.of(
				a.customerName(),
				a.appointmentDate().format(DATE_FORMAT),
				a.slotTime().format(TIME_FORMAT)));
	}

	private void send(String phone, String userName, String template, List<String> params) {
		String to = toInternational(phone);
		if (to == null) {
			log.warn("WhatsApp: skipping message, phone number is not usable");
			return;
		}
		if (!props.ready()) {
			log.info("WhatsApp is not enabled; would send '{}' to number ending {}", template, last4(to));
			return;
		}
		executor.execute(() -> {
			try {
				if (props.isAisensy()) {
					sendViaAisensy(to, userName, template, params);
				}
				else {
					sendViaMeta(to, template, params);
				}
				log.info("WhatsApp '{}' sent via {} to number ending {}", template, props.provider(), last4(to));
			}
			catch (Exception e) {
				log.warn("WhatsApp '{}' via {} to number ending {} failed: {}",
						template, props.provider(), last4(to), e.getMessage());
			}
		});
	}

	private void sendViaAisensy(String to, String userName, String campaign, List<String> params) {
		client.post()
				.uri(AISENSY_PATH)
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of(
						"apiKey", props.apiKey(),
						"campaignName", campaign,
						"destination", "+" + to,
						"userName", userName,
						"source", "Appointment booking",
						"templateParams", params))
				.retrieve()
				.toBodilessEntity();
	}

	private void sendViaMeta(String to, String template, List<String> params) {
		List<Map<String, String>> parameters = params.stream()
				.map(p -> Map.of("type", "text", "text", p)).toList();
		client.post()
				.uri("/{version}/{id}/messages", props.apiVersion(), props.phoneNumberId())
				.header("Authorization", "Bearer " + props.accessToken())
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of(
						"messaging_product", "whatsapp",
						"to", to,
						"type", "template",
						"template", Map.of(
								"name", template,
								"language", Map.of("code", props.languageCode()),
								"components", List.of(Map.of("type", "body", "parameters", parameters)))))
				.retrieve()
				.toBodilessEntity();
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
