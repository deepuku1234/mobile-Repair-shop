package com.example.mobile_shop_repair.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.StatusUpdateRequest;
import com.example.mobile_shop_repair.model.Appointment;
import com.example.mobile_shop_repair.model.RepairJob;
import com.example.mobile_shop_repair.service.AppointmentService;
import com.example.mobile_shop_repair.service.WhatsAppService;

/** Staff-side appointment management (login required). */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

	private final AppointmentService service;
	private final WhatsAppService whatsApp;

	public AppointmentController(AppointmentService service, WhatsAppService whatsApp) {
		this.service = service;
		this.whatsApp = whatsApp;
	}

	/** With ?date=YYYY-MM-DD returns that day, otherwise all upcoming appointments. */
	@GetMapping
	public List<Appointment> list(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return service.list(date);
	}

	@PatchMapping("/{id}/status")
	public Appointment updateStatus(@PathVariable long id, @RequestBody StatusUpdateRequest body) {
		Appointment before = service.get(id);
		Appointment after = service.updateStatus(id, body.status());
		// Tell the customer when the shop cancels a booking that was still active.
		if ("BOOKED".equals(before.status()) && "CANCELLED".equals(after.status())) {
			whatsApp.sendAppointmentCancelled(after);
		}
		return after;
	}

	/** Customer arrived: creates a repair job from the appointment. */
	@PostMapping("/{id}/convert")
	public ResponseEntity<RepairJob> convert(@PathVariable long id) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.convertToJob(id));
	}
}
