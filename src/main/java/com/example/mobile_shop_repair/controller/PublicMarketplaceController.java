package com.example.mobile_shop_repair.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.EnquiryRequest;
import com.example.mobile_shop_repair.dto.SellPhoneRequest;
import com.example.mobile_shop_repair.dto.SellRequestLookup;
import com.example.mobile_shop_repair.model.PublicUsedPhone;
import com.example.mobile_shop_repair.model.SellRequest;
import com.example.mobile_shop_repair.model.SellRequestStatus;
import com.example.mobile_shop_repair.service.SellRequestService;
import com.example.mobile_shop_repair.service.UsedPhoneService;
import com.example.mobile_shop_repair.service.WhatsAppService;

import jakarta.servlet.http.HttpServletRequest;

/** Public (no login) endpoints for buying and selling second-hand phones. */
@RestController
@RequestMapping("/api/public")
public class PublicMarketplaceController {

	private final UsedPhoneService phones;
	private final SellRequestService sellRequests;
	private final WhatsAppService whatsApp;

	public PublicMarketplaceController(UsedPhoneService phones, SellRequestService sellRequests,
			WhatsAppService whatsApp) {
		this.phones = phones;
		this.sellRequests = sellRequests;
		this.whatsApp = whatsApp;
	}

	@GetMapping("/used-phones")
	public List<PublicUsedPhone> catalogue(@RequestParam(required = false) String brand,
			@RequestParam(required = false) String q, @RequestParam(required = false) BigDecimal maxPrice) {
		return phones.catalogue(brand, q, maxPrice);
	}

	@GetMapping("/used-phones/{id}")
	public PublicUsedPhone get(@PathVariable long id) {
		return phones.publicGet(id);
	}

	@PostMapping("/used-phones/{id}/enquiries")
	public ResponseEntity<Map<String, String>> enquire(@PathVariable long id, @RequestBody EnquiryRequest body,
			HttpServletRequest request) {
		whatsApp.sendStaffEnquiryAlert(phones.enquire(id, body, request.getRemoteAddr()));
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(Map.of("message", "Thanks! The shop will contact you soon."));
	}

	@PostMapping("/sell-requests")
	public ResponseEntity<SellRequestStatus> sell(@RequestBody SellPhoneRequest body, HttpServletRequest request) {
		SellRequest created = sellRequests.submit(body, request.getRemoteAddr());
		whatsApp.sendStaffSellRequestAlert(created);
		return ResponseEntity.status(HttpStatus.CREATED).body(sellRequests.customerView(created));
	}

	@PostMapping("/sell-requests/lookup")
	public SellRequestStatus lookup(@RequestBody SellRequestLookup body, HttpServletRequest request) {
		return sellRequests.lookup(body, request.getRemoteAddr());
	}

	@PostMapping("/sell-requests/cancel")
	public SellRequestStatus cancel(@RequestBody SellRequestLookup body, HttpServletRequest request) {
		return sellRequests.cancelByCustomer(body, request.getRemoteAddr());
	}
}
