package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.config.BookingProperties;
import com.example.mobile_shop_repair.config.WhatsAppProperties;
import com.example.mobile_shop_repair.dto.BookingRequest;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.exception.TooManyRequestsException;
import com.example.mobile_shop_repair.model.Appointment;
import com.example.mobile_shop_repair.model.BookingInfo;
import com.example.mobile_shop_repair.model.RepairJob;
import com.example.mobile_shop_repair.model.SlotInfo;
import com.example.mobile_shop_repair.repository.AppointmentRepository;
import com.example.mobile_shop_repair.repository.RepairPriceRepository;
import com.example.mobile_shop_repair.util.Validation;

@Service
public class AppointmentService {

	public static final Set<String> STATUSES = Set.of("BOOKED", "ARRIVED", "CANCELLED", "NO_SHOW");

	private static final int MAX_BOOKINGS_PER_IP_PER_HOUR = 10;

	private final AppointmentRepository appointments;
	private final RepairJobService jobs;
	private final BookingProperties props;
	private final RateLimiter rateLimiter;
	private final WhatsAppProperties whatsApp;
	private final RepairPriceRepository prices;
	private final OtpService otp;

	public AppointmentService(AppointmentRepository appointments, RepairJobService jobs,
			BookingProperties props, RateLimiter rateLimiter, WhatsAppProperties whatsApp,
			RepairPriceRepository prices, OtpService otp) {
		this.prices = prices;
		this.otp = otp;
		this.appointments = appointments;
		this.jobs = jobs;
		this.props = props;
		this.rateLimiter = rateLimiter;
		this.whatsApp = whatsApp;
	}

	/* ---------- public (customer) side ---------- */

	public BookingInfo info() {
		LocalDate today = LocalDate.now();
		List<String> days = props.days().stream().sorted().map(Enum::name).toList();
		return new BookingInfo(props.open(), props.close(), props.slotMinutes(), days,
				today, today.plusDays(props.maxDaysAhead()), whatsApp.ready(), otp.isRequired());
	}

	public List<SlotInfo> slots(LocalDate date) {
		validateDate(date);
		LocalDate today = LocalDate.now();
		LocalTime now = LocalTime.now();
		List<SlotInfo> out = new ArrayList<>();
		// Any number of customers may book the same time (staff work in parallel), so only times that
		// have already passed today are unavailable.
		for (LocalTime t : allSlotTimes()) {
			boolean past = date.equals(today) && !t.isAfter(now);
			out.add(new SlotInfo(t, !past));
		}
		return out;
	}

	@Transactional
	public Appointment book(BookingRequest r, String clientKey) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		if (!rateLimiter.tryAcquire("book:" + clientKey, MAX_BOOKINGS_PER_IP_PER_HOUR, Duration.ofHours(1))) {
			throw new TooManyRequestsException("Too many booking attempts. Please try again later.");
		}
		String name = Validation.required(r.customerName(), "name", 100);
		String phone = Validation.required(r.phone(), "phone", 30);
		String phoneKey = phoneKey(phone);
		// When verification is on, the visitor must have entered the WhatsApp code for THIS number.
		otp.requireVerified(r.otpToken(), phone, OtpService.BOOK);
		String brand = Validation.required(r.deviceBrand(), "device brand", 50);
		String model = Validation.required(r.deviceModel(), "device model", 80);
		String issue = Validation.required(r.issue(), "issue", 500);
		if (r.date() == null || r.time() == null) {
			throw new BadRequestException("date and time are required");
		}
		validateDate(r.date());

		LocalTime time = r.time().withSecond(0).withNano(0);
		SlotInfo slot = slots(r.date()).stream().filter(s -> s.time().equals(time)).findFirst()
				.orElseThrow(() -> new BadRequestException("That is not a valid time slot"));
		if (!slot.available()) {
			throw new ConflictException("Sorry, that time has already passed. Please pick another.");
		}
		if (appointments.countActiveByPhone(phoneKey, LocalDate.now()) >= props.maxActivePerPhone()) {
			throw new BadRequestException("This phone number already has the maximum of "
					+ props.maxActivePerPhone() + " upcoming bookings");
		}
		Delivery delivery = delivery(r);
		long id;
		try {
			// The price is looked up here, never taken from the request, so it cannot be tampered with.
			BigDecimal estimate = prices.findPrice(brand, model, issue).orElse(null);
			id = appointments.insert(new Appointment(null, name, phone, brand, model, issue,
					r.date(), time, "BOOKED", null, estimate, null,
					delivery.type(), delivery.address(), delivery.landmark(), delivery.pincode(),
					delivery.lat(), delivery.lng(), delivery.accuracyM()), phoneKey);
		}
		catch (DuplicateKeyException e) {
			throw new ConflictException("This phone number already has a booking at that time.");
		}
		return get(id);
	}

	/** How the phone reaches the shop, checked. The address and pin are only kept for a pickup. */
	private record Delivery(String type, String address, String landmark, String pincode,
			BigDecimal lat, BigDecimal lng, Integer accuracyM) {
	}

	/** Longest distance error accepted for a pin, in metres (a rough network position can be kilometres off). */
	private static final int MAX_PIN_ACCURACY_M = 1_000_000;

	private static Delivery delivery(BookingRequest r) {
		String type = r.serviceType() == null || r.serviceType().isBlank()
				? Appointment.VISIT : r.serviceType().trim().toUpperCase(Locale.ROOT);
		if (Appointment.VISIT.equals(type)) {
			return new Delivery(type, null, null, null, null, null, null);
		}
		if (!Appointment.PICKUP.equals(type)) {
			throw new BadRequestException("serviceType must be VISIT or PICKUP");
		}
		// The pin is optional, but when it is sent it must be a real position: both coordinates, in range.
		BigDecimal lat = null;
		BigDecimal lng = null;
		Integer accuracy = null;
		if (r.pickupLat() != null || r.pickupLng() != null) {
			if (r.pickupLat() == null || r.pickupLng() == null) {
				throw new BadRequestException("The location needs both a latitude and a longitude");
			}
			lat = r.pickupLat().setScale(6, RoundingMode.HALF_UP);
			lng = r.pickupLng().setScale(6, RoundingMode.HALF_UP);
			boolean inRange = lat.abs().compareTo(BigDecimal.valueOf(90)) <= 0
					&& lng.abs().compareTo(BigDecimal.valueOf(180)) <= 0;
			// 0,0 is what a phone reports when it has no position at all.
			if (!inRange || (lat.signum() == 0 && lng.signum() == 0)) {
				throw new BadRequestException("That location is not valid. Please try again or type the address");
			}
			if (r.pickupAccuracyM() != null) {
				if (r.pickupAccuracyM() < 0 || r.pickupAccuracyM() > MAX_PIN_ACCURACY_M) {
					throw new BadRequestException("That location accuracy is not valid");
				}
				accuracy = r.pickupAccuracyM();
			}
		}

		// With a saved location the typed address is optional (the pickup person can navigate to the pin), but
		// anything typed is still checked. Without one, the address and pincode are required.
		boolean pinned = lat != null;
		String address = pinned
				? Validation.optional(r.pickupAddress(), "pickup address", 300)
				: Validation.required(r.pickupAddress(), "pickup address", 300);
		if (address != null && !pinned && address.length() < 10) {
			throw new BadRequestException("Please enter the full pickup address (house, street and area)");
		}
		String pincode = pinned
				? Validation.optional(r.pickupPincode(), "pincode", 10)
				: Validation.required(r.pickupPincode(), "pincode", 10);
		if (pincode != null) {
			pincode = pincode.replaceAll("\\s", "");
			if (!pincode.matches("[1-9][0-9]{5}")) {
				throw new BadRequestException("Please enter a valid 6-digit pincode");
			}
		}
		String landmark = Validation.optional(r.pickupLandmark(), "landmark", 100);
		return new Delivery(type, address, landmark, pincode, lat, lng, accuracy);
	}

	/** Cancellation without a verification token (used while verification is off, and by tests). */
	public Appointment cancelByCustomer(Long id, String phone, String clientKey) {
		return cancelByCustomer(id, phone, null, clientKey);
	}

	/**
	 * Customer cancellation: requires the booking reference and the phone number used to book, and, when
	 * verification is on, a token proving the customer owns that number (booking numbers are easy to guess).
	 */
	public Appointment cancelByCustomer(Long id, String phone, String otpToken, String clientKey) {
		if (!rateLimiter.tryAcquire("cancel:" + clientKey, MAX_BOOKINGS_PER_IP_PER_HOUR, Duration.ofHours(1))) {
			throw new TooManyRequestsException("Too many attempts. Please try again later.");
		}
		if (id == null || phone == null || phone.isBlank()) {
			throw new BadRequestException("Booking reference and phone number are required");
		}
		otp.requireVerified(otpToken, phone, OtpService.CANCEL);
		Appointment a = appointments.findById(id)
				.filter(x -> phoneKey(x.phone()).equals(phoneKey(phone)))
				.orElseThrow(() -> new NotFoundException("No booking found for that reference and phone number"));
		if (!"BOOKED".equals(a.status())) {
			throw new BadRequestException("This booking can no longer be cancelled");
		}
		appointments.updateStatus(id, "CANCELLED");
		return get(id);
	}

	/* ---------- staff side ---------- */

	/** Appointments on a given date, or all upcoming ones when date is null. */
	public List<Appointment> list(LocalDate date) {
		return date == null ? appointments.findFrom(LocalDate.now()) : appointments.findOn(date);
	}

	public Appointment get(long id) {
		return appointments.findById(id).orElseThrow(() -> new NotFoundException("Appointment", id));
	}

	public Appointment updateStatus(long id, String status) {
		String s = status == null ? "" : status.trim().toUpperCase();
		if (!STATUSES.contains(s)) {
			throw new BadRequestException("status must be one of " + STATUSES);
		}
		if (appointments.updateStatus(id, s) == 0) {
			throw new NotFoundException("Appointment", id);
		}
		return get(id);
	}

	/** Customer has arrived: create a repair job from the booking and mark it ARRIVED. */
	@Transactional
	public RepairJob convertToJob(long id) {
		Appointment a = get(id);
		if (a.repairJobId() != null) {
			throw new BadRequestException("A repair job was already created for this appointment");
		}
		if ("CANCELLED".equals(a.status()) || "NO_SHOW".equals(a.status())) {
			throw new BadRequestException("A " + a.status() + " appointment cannot be converted");
		}
		RepairJob job = jobs.create(new RepairJob(null, null, a.customerName(), a.phone(),
				a.deviceBrand(), a.deviceModel(), null, a.issue(), "RECEIVED", null,
				a.estimatedPrice() == null ? BigDecimal.ZERO : a.estimatedPrice(), BigDecimal.ZERO, null));
		appointments.markArrived(id, job.id());
		return job;
	}

	/* ---------- helpers ---------- */

	private void validateDate(LocalDate date) {
		if (date == null) {
			throw new BadRequestException("date is required");
		}
		LocalDate today = LocalDate.now();
		if (date.isBefore(today)) {
			throw new BadRequestException("That date has already passed");
		}
		if (date.isAfter(today.plusDays(props.maxDaysAhead()))) {
			throw new BadRequestException("Bookings open up to " + props.maxDaysAhead() + " days ahead");
		}
		if (!props.days().contains(date.getDayOfWeek())) {
			throw new BadRequestException("The shop is closed on " + date.getDayOfWeek());
		}
	}

	private List<LocalTime> allSlotTimes() {
		int step = Math.max(5, props.slotMinutes());
		int open = props.openTime().getHour() * 60 + props.openTime().getMinute();
		int close = props.closeTime().getHour() * 60 + props.closeTime().getMinute();
		List<LocalTime> times = new ArrayList<>();
		for (int m = open; m + step <= close; m += step) {
			times.add(LocalTime.of(m / 60, m % 60));
		}
		times.sort(Comparator.naturalOrder());
		return times;
	}

	/** Normalised phone number used to match bookings: digits only, ignoring a country code. */
	private String phoneKey(String phone) {
		String digits = phone == null ? "" : phone.replaceAll("\\D", "");
		if (digits.length() < 7 || digits.length() > 15 || !phone.matches("[0-9+()\\-\\s]{7,30}")) {
			throw new BadRequestException("Please enter a valid phone number");
		}
		// Compare on the last 10 digits so "+91 98000 11111" and "98000 11111" are the same number.
		return digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
	}
}
