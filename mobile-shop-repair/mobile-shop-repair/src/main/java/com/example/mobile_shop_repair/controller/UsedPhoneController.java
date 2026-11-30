package com.example.mobile_shop_repair.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.mobile_shop_repair.dto.OfferRequest;
import com.example.mobile_shop_repair.dto.PurchaseRequest;
import com.example.mobile_shop_repair.dto.SaleRequest;
import com.example.mobile_shop_repair.dto.StatusUpdateRequest;
import com.example.mobile_shop_repair.model.BuyEnquiry;
import com.example.mobile_shop_repair.model.SellRequest;
import com.example.mobile_shop_repair.model.UsedPhone;
import com.example.mobile_shop_repair.service.SellRequestService;
import com.example.mobile_shop_repair.service.UsedPhoneService;
import com.example.mobile_shop_repair.service.WhatsAppService;

/** Staff-side management of second-hand phones, sell requests and buy enquiries (login required). */
@RestController
@RequestMapping("/api")
public class UsedPhoneController {

	private final UsedPhoneService phones;
	private final SellRequestService sellRequests;
	private final WhatsAppService whatsApp;

	public UsedPhoneController(UsedPhoneService phones, SellRequestService sellRequests, WhatsAppService whatsApp) {
		this.phones = phones;
		this.sellRequests = sellRequests;
		this.whatsApp = whatsApp;
	}

	/* ---------- listings ---------- */

	@GetMapping("/used-phones")
	public List<UsedPhone> list(@RequestParam(required = false) String status,
			@RequestParam(required = false) String q) {
		return phones.list(status, q);
	}

	@PostMapping("/used-phones")
	public ResponseEntity<UsedPhone> create(@RequestBody UsedPhone body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(phones.create(body));
	}

	@PutMapping("/used-phones/{id}")
	public UsedPhone update(@PathVariable long id, @RequestBody UsedPhone body) {
		return phones.update(id, body);
	}

	@PatchMapping("/used-phones/{id}/status")
	public UsedPhone updateStatus(@PathVariable long id, @RequestBody StatusUpdateRequest body) {
		return phones.updateStatus(id, body.status());
	}

	@PostMapping("/used-phones/{id}/sell")
	public UsedPhone sell(@PathVariable long id, @RequestBody SaleRequest body) {
		return phones.sell(id, body);
	}

	@DeleteMapping("/used-phones/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id) {
		phones.delete(id);
		return ResponseEntity.noContent().build();
	}

	/* ---------- customers selling to the shop ---------- */

	@GetMapping("/sell-requests")
	public List<SellRequest> sellRequests(@RequestParam(required = false) String status) {
		return sellRequests.list(status);
	}

	@PostMapping("/sell-requests/{id}/offer")
	public SellRequest offer(@PathVariable long id, @RequestBody OfferRequest body) {
		SellRequest offered = sellRequests.makeOffer(id, body);
		whatsApp.sendOfferMade(offered);
		return offered;
	}

	@PostMapping("/sell-requests/{id}/reject")
	public SellRequest reject(@PathVariable long id, @RequestBody(required = false) OfferRequest body) {
		return sellRequests.reject(id, body);
	}

	@PostMapping("/sell-requests/{id}/purchase")
	public ResponseEntity<UsedPhone> purchase(@PathVariable long id, @RequestBody PurchaseRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(sellRequests.purchase(id, body));
	}

	/* ---------- customers wanting to buy ---------- */

	@GetMapping("/buy-enquiries")
	public List<BuyEnquiry> enquiries(@RequestParam(required = false) String status) {
		return phones.listEnquiries(status);
	}

	@PatchMapping("/buy-enquiries/{id}/status")
	public BuyEnquiry updateEnquiry(@PathVariable long id, @RequestBody StatusUpdateRequest body) {
		return phones.updateEnquiryStatus(id, body.status());
	}
}
