package com.example.mobile_shop_repair.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.PartUsageRequest;
import com.example.mobile_shop_repair.dto.PaymentRequest;
import com.example.mobile_shop_repair.model.Invoice;
import com.example.mobile_shop_repair.service.BillingService;

@RestController
@RequestMapping("/api/repairs/{jobId}")
public class BillingController {

	private final BillingService service;

	public BillingController(BillingService service) {
		this.service = service;
	}

	@GetMapping("/invoice")
	public Invoice invoice(@PathVariable long jobId) {
		return service.invoice(jobId);
	}

	@PostMapping("/parts")
	public ResponseEntity<Invoice> addPart(@PathVariable long jobId, @RequestBody PartUsageRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(service.addPart(jobId, body.partId(), body.quantity()));
	}

	@DeleteMapping("/parts/{lineId}")
	public Invoice removePart(@PathVariable long jobId, @PathVariable long lineId) {
		return service.removePart(jobId, lineId);
	}

	@PostMapping("/payments")
	public ResponseEntity<Invoice> pay(@PathVariable long jobId, @RequestBody PaymentRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.pay(jobId, body.amount(), body.method()));
	}
}
