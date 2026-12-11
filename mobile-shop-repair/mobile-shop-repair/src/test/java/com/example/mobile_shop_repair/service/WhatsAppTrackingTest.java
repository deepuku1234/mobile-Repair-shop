package com.example.mobile_shop_repair.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.example.mobile_shop_repair.model.Appointment;
import com.example.mobile_shop_repair.model.WhatsAppMessage;
import com.example.mobile_shop_repair.repository.WhatsAppMessageRepository;
import com.example.mobile_shop_repair.support.AbstractDatabaseTest;

class WhatsAppTrackingTest extends AbstractDatabaseTest {

	@Autowired
	WhatsAppService whatsApp;

	@Autowired
	WhatsAppMessageRepository messages;

	@Autowired
	JdbcClient jdbc;

	@BeforeEach
	void resetFake() {
		WHATSAPP.reset();
	}

	private Appointment appointmentFor(String tenDigitPhone) {
		return new Appointment(1L, "Asha", tenDigitPhone, "Samsung", "Galaxy A35", "Screen Replacement",
				LocalDate.now().plusDays(1), LocalTime.of(10, 30), "BOOKED", null, null, null,
				Appointment.VISIT, null, null, null, null, null, null);
	}

	/** The sending runs in the background, so wait for its record to appear. */
	private WhatsAppMessage awaitRecord(String internationalPhone) throws InterruptedException {
		for (int i = 0; i < 200; i++) {
			List<WhatsAppMessage> rows = messages.findRecent(500).stream()
					.filter(m -> m.phone().equals(internationalPhone)).toList();
			if (!rows.isEmpty()) {
				return rows.get(0);
			}
			Thread.sleep(50);
		}
		throw new AssertionError("No WhatsApp record appeared for " + internationalPhone);
	}

	@Test
	void anAcceptedMessageIsRecordedAsSent() throws Exception {
		whatsApp.sendAppointmentConfirmed(appointmentFor("9876500101"));

		WhatsAppMessage m = awaitRecord("919876500101");

		assertThat(m.status()).isEqualTo("SENT");
		assertThat(m.attempts()).isEqualTo(1);
		assertThat(m.httpStatus()).isEqualTo(200);
		assertThat(m.response()).contains("submitted_message_id");
		assertThat(m.provider()).isEqualTo("aisensy");
		assertThat(WHATSAPP.requests()).hasSize(1);
		assertThat(WHATSAPP.requests().get(0)).contains("\"campaignName\":\"appointment_confirmation\"")
				.contains("\"destination\":\"+919876500101\"").contains("\"apiKey\":\"test-key\"");
	}

	@Test
	void temporaryServerErrorsAreRetriedUntilTheyWork() throws Exception {
		WHATSAPP.enqueue(500, "{\"error\":\"boom\"}");
		WHATSAPP.enqueue(503, "{\"error\":\"busy\"}");

		whatsApp.sendAppointmentConfirmed(appointmentFor("9876500102"));
		WhatsAppMessage m = awaitRecord("919876500102");

		assertThat(m.status()).isEqualTo("SENT");
		assertThat(m.attempts()).isEqualTo(3);
		assertThat(WHATSAPP.requests()).hasSize(3);
	}

	@Test
	void givesUpAfterTheMaximumNumberOfAttempts() throws Exception {
		WHATSAPP.enqueue(500, "{\"error\":\"down\"}");
		WHATSAPP.enqueue(500, "{\"error\":\"down\"}");
		WHATSAPP.enqueue(500, "{\"error\":\"down\"}");

		whatsApp.sendAppointmentConfirmed(appointmentFor("9876500103"));
		WhatsAppMessage m = awaitRecord("919876500103");

		assertThat(m.status()).isEqualTo("FAILED");
		assertThat(m.attempts()).isEqualTo(3);
		assertThat(m.httpStatus()).isEqualTo(500);
		assertThat(m.response()).contains("down");
	}

	@Test
	void aRejectedRequestIsNotRetriedAndKeepsTheProvidersReason() throws Exception {
		WHATSAPP.enqueue(401, "{\"message\":\"Invalid API key\"}");

		whatsApp.sendAppointmentConfirmed(appointmentFor("9876500104"));
		WhatsAppMessage m = awaitRecord("919876500104");

		assertThat(m.status()).isEqualTo("FAILED");
		assertThat(m.attempts()).isEqualTo(1);
		assertThat(m.httpStatus()).isEqualTo(401);
		assertThat(m.response()).contains("Invalid API key");
		assertThat(WHATSAPP.requests()).hasSize(1);
	}

	@Test
	void anOkAnswerThatSaysItFailedIsRecordedAsFailed() throws Exception {
		WHATSAPP.enqueue(200, "{\"success\":\"false\",\"message\":\"Campaign not live\"}");

		whatsApp.sendAppointmentConfirmed(appointmentFor("9876500105"));
		WhatsAppMessage m = awaitRecord("919876500105");

		assertThat(m.status()).isEqualTo("FAILED");
		assertThat(m.attempts()).isEqualTo(1);
		assertThat(m.response()).contains("Campaign not live");
		assertThat(m.error()).contains("reported a failure");
	}
}
