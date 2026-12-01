package com.example.mobile_shop_repair.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.example.mobile_shop_repair.dto.BookingRequest;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.model.Appointment;
import com.example.mobile_shop_repair.model.RepairJob;
import com.example.mobile_shop_repair.model.SlotInfo;
import com.example.mobile_shop_repair.support.AbstractDatabaseTest;

class AppointmentFlowTest extends AbstractDatabaseTest {

	@Autowired
	AppointmentService appointments;

	@Autowired
	JdbcClient jdbc;

	/** The next open day (the shop is closed on Sundays) that is not today, so no slot is already in the past. */
	private static LocalDate nextOpenDay() {
		LocalDate d = LocalDate.now().plusDays(1);
		while (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
			d = d.plusDays(1);
		}
		return d;
	}

	private BookingRequest request(String phone, String brand, String model, String issue, LocalTime time) {
		return new BookingRequest("Test Customer", phone, brand, model, issue, nextOpenDay(), time);
	}

	@Test
	void bookingStoresThePriceFromTheRepairPriceList() {
		BigDecimal listed = jdbc.sql("""
				SELECT p.price FROM repair_price p
				JOIN phone_model m ON m.id = p.model_id JOIN repair_issue i ON i.id = p.issue_id
				WHERE m.model = 'Galaxy A35' AND i.name = 'Screen Replacement'
				""").query(BigDecimal.class).single();

		Appointment booked = appointments.book(
				request("9876500001", "Samsung", "Galaxy A35", "Screen Replacement", LocalTime.of(9, 0)), "ip-price-1");

		assertThat(listed).isGreaterThan(BigDecimal.ZERO);
		assertThat(booked.estimatedPrice()).isEqualByComparingTo(listed);
		assertThat(booked.status()).isEqualTo("BOOKED");
	}

	@Test
	void matchingIgnoresLetterCase() {
		Appointment booked = appointments.book(
				request("9876500002", "SAMSUNG", "galaxy a35", "screen replacement", LocalTime.of(9, 30)), "ip-price-2");

		assertThat(booked.estimatedPrice()).isNotNull();
	}

	@Test
	void anIssueThatIsNotListedHasNoPriceButStillBooks() {
		Appointment booked = appointments.book(
				request("9876500003", "Samsung", "Galaxy A35", "Phone fell in a river", LocalTime.of(10, 0)), "ip-price-3");

		assertThat(booked.estimatedPrice()).isNull();
	}

	@Test
	void anUnlistedDeviceHasNoPriceButStillBooks() {
		Appointment booked = appointments.book(
				request("9876500004", "Nokia", "G42", "Screen Replacement", LocalTime.of(10, 30)), "ip-price-4");

		assertThat(booked.estimatedPrice()).isNull();
	}

	@Test
	void arrivalCopiesTheEstimateToTheRepairJob() {
		Appointment booked = appointments.book(
				request("9876500005", "Apple", "iPhone 14", "Battery Replacement", LocalTime.of(11, 0)), "ip-job-1");

		RepairJob job = appointments.convertToJob(booked.id());

		assertThat(booked.estimatedPrice()).isGreaterThan(BigDecimal.ZERO);
		assertThat(job.estimatedCost()).isEqualByComparingTo(booked.estimatedPrice());
	}

	@Test
	void arrivalWithoutAPriceStartsTheJobAtZero() {
		Appointment booked = appointments.book(
				request("9876500006", "Nokia", "G42", "Screen Replacement", LocalTime.of(11, 30)), "ip-job-2");

		RepairJob job = appointments.convertToJob(booked.id());

		assertThat(job.estimatedCost()).isEqualByComparingTo(BigDecimal.ZERO);
	}

	@Test
	void manyCustomersCanBookTheSameTime() {
		Appointment a = appointments.book(
				request("9876500007", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(12, 0)), "ip-many-1");
		Appointment b = appointments.book(
				request("9876500008", "Apple", "iPhone 14", "Battery Replacement", LocalTime.of(12, 0)), "ip-many-2");
		Appointment c = appointments.book(
				request("9876500014", "Redmi", "Redmi Note 13", "Screen Replacement", LocalTime.of(12, 0)), "ip-many-3");

		assertThat(List.of(a.id(), b.id(), c.id())).doesNotHaveDuplicates();
		assertThat(List.of(a.slotTime(), b.slotTime(), c.slotTime())).containsOnly(LocalTime.of(12, 0));
		assertThat(List.of(a.status(), b.status(), c.status())).containsOnly("BOOKED");
	}

	@Test
	void aTimeStaysAvailableHoweverManyHaveBookedIt() {
		appointments.book(request("9876500015", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(16, 0)), "ip-open-1");
		appointments.book(request("9876500016", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(16, 0)), "ip-open-2");

		SlotInfo slot = appointments.slots(nextOpenDay()).stream()
				.filter(s -> s.time().equals(LocalTime.of(16, 0))).findFirst().orElseThrow();

		assertThat(slot.available()).isTrue();
	}

	@Test
	void theSamePhoneCannotHoldTheSameTimeTwice() {
		appointments.book(request("9876500017", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(16, 30)), "ip-same-1");

		assertThatThrownBy(() -> appointments.book(
				request("9876500017", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(16, 30)), "ip-same-2"))
				.isInstanceOf(ConflictException.class)
				.hasMessageContaining("already has a booking at that time");
	}

	@Test
	void aCancelledBookingFreesTheTimeForTheSamePhone() {
		Appointment first = appointments.book(
				request("9876500009", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(12, 30)), "ip-cancel-1");
		appointments.cancelByCustomer(first.id(), "9876500009", "ip-cancel-1");

		Appointment second = appointments.book(
				request("9876500009", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(12, 30)), "ip-cancel-2");

		assertThat(second.id()).isNotEqualTo(first.id());
	}

	@Test
	void cancelNeedsTheNumberUsedToBook() {
		Appointment booked = appointments.book(
				request("9876500011", "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(13, 0)), "ip-cancel-3");

		assertThatThrownBy(() -> appointments.cancelByCustomer(booked.id(), "9111111111", "ip-cancel-3"))
				.hasMessageContaining("No booking found");
	}

	@Test
	void sundayIsRejected() {
		LocalDate sunday = LocalDate.now().plusDays(1);
		while (sunday.getDayOfWeek() != DayOfWeek.SUNDAY) {
			sunday = sunday.plusDays(1);
		}
		BookingRequest onSunday = new BookingRequest("Test", "9876500012", "Samsung", "Galaxy A35",
				"Camera Repair", sunday, LocalTime.of(9, 0));

		assertThatThrownBy(() -> appointments.book(onSunday, "ip-sunday")).isInstanceOf(BadRequestException.class);
	}

	@Test
	void aPhoneNumberCanHoldOnlyThreeUpcomingBookings() {
		String phone = "9876500013";
		appointments.book(request(phone, "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(14, 0)), "ip-max");
		appointments.book(request(phone, "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(14, 30)), "ip-max");
		appointments.book(request(phone, "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(15, 0)), "ip-max");

		assertThatThrownBy(() -> appointments.book(
				request(phone, "Samsung", "Galaxy A35", "Camera Repair", LocalTime.of(15, 30)), "ip-max"))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("maximum");
	}
}
