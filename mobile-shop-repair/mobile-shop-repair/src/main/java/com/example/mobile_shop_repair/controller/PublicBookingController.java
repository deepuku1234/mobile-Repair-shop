package com.example.mobile_shop_repair.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.BookingRequest;
import com.example.mobile_shop_repair.dto.CancelBookingRequest;
import com.example.mobile_shop_repair.model.Appointment;
import com.example.mobile_shop_repair.model.BookingInfo;
import com.example.mobile_shop_repair.model.SlotInfo;
import com.example.mobile_shop_repair.service.AppointmentService;
import com.example.mobile_shop_repair.service.WhatsAppService;

import jakarta.servlet.http.HttpServletRequest;

/** Public (no login) endpoints used by the customer booking page. */
@RestController
@RequestMapping("/api/public")
public class PublicBookingController {

	private final AppointmentService service;
	private final WhatsAppService whatsApp;

	public PublicBookingController(AppointmentService service, WhatsAppService whatsApp) {
		this.service = service;
		this.whatsApp = whatsApp;
	}

	@GetMapping("/booking-info")
	public BookingInfo info() {
		return service.info();
	}

	@GetMapping("/slots")
	public List<SlotInfo> slots(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return service.slots(date);
	}

	@PostMapping("/appointments")
	public ResponseEntity<Appointment> book(@RequestBody BookingRequest body, HttpServletRequest request) {
		Appointment booked = service.book(body, request.getRemoteAddr());
		whatsApp.sendAppointmentConfirmed(booked);
		return ResponseEntity.status(HttpStatus.CREATED).body(booked);
	}

	@PostMapping("/appointments/cancel")
	public Appointment cancel(@RequestBody CancelBookingRequest body, HttpServletRequest request) {
		Appointment cancelled = service.cancelByCustomer(body.id(), body.phone(), body.otpToken(), request.getRemoteAddr());
		whatsApp.sendAppointmentCancelled(cancelled);
		return cancelled;
	}
}
