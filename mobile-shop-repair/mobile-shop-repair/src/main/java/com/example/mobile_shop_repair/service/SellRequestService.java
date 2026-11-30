package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.dto.OfferRequest;
import com.example.mobile_shop_repair.dto.PurchaseRequest;
import com.example.mobile_shop_repair.dto.SellPhoneRequest;
import com.example.mobile_shop_repair.dto.SellRequestLookup;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.exception.TooManyRequestsException;
import com.example.mobile_shop_repair.model.SellRequest;
import com.example.mobile_shop_repair.model.SellRequestStatus;
import com.example.mobile_shop_repair.model.UsedPhone;
import com.example.mobile_shop_repair.repository.SellRequestRepository;
import com.example.mobile_shop_repair.util.Validation;

/**
 * Customers offering their phone to the shop.
 * Flow: PENDING -> OFFERED (staff price) -> PURCHASED (customer agreed in shop; phone is listed),
 * or REJECTED / CANCELLED at any point before purchase.
 */
@Service
public class SellRequestService {

	public static final Set<String> STATUSES = Set.of("PENDING", "OFFERED", "PURCHASED", "REJECTED", "CANCELLED");

	private static final int MAX_SUBMISSIONS_PER_IP_PER_HOUR = 5;
	private static final int MAX_LOOKUPS_PER_IP_PER_HOUR = 20;
	private static final int MAX_OPEN_PER_PHONE = 3;

	private final SellRequestRepository requests;
	private final UsedPhoneService usedPhones;
	private final RateLimiter rateLimiter;

	public SellRequestService(SellRequestRepository requests, UsedPhoneService usedPhones, RateLimiter rateLimiter) {
		this.requests = requests;
		this.usedPhones = usedPhones;
		this.rateLimiter = rateLimiter;
	}

	/* ---------- public (customer) side ---------- */

	public SellRequest submit(SellPhoneRequest r, String clientKey) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		if (!rateLimiter.tryAcquire("sell:" + clientKey, MAX_SUBMISSIONS_PER_IP_PER_HOUR, Duration.ofHours(1))) {
			throw new TooManyRequestsException("Too many requests. Please try again later.");
		}
		String name = Validation.required(r.name(), "name", 100);
		String phone = Validation.required(r.phone(), "phone", 30);
		String key = Validation.phoneKey(phone);
		String brand = Validation.required(r.brand(), "brand", 50);
		String model = Validation.required(r.model(), "model", 80);
		String grade = r.conditionGrade() == null ? "" : r.conditionGrade().trim().toUpperCase();
		if (!UsedPhoneService.GRADES.contains(grade)) {
			throw new BadRequestException("conditionGrade must be one of " + UsedPhoneService.GRADES);
		}
		BigDecimal asking = Validation.positiveMoney(r.askingPrice(), "askingPrice");
		if (requests.countOpenByPhone(key) >= MAX_OPEN_PER_PHONE) {
			throw new BadRequestException("This phone number already has " + MAX_OPEN_PER_PHONE
					+ " open requests. Please wait for the shop to respond.");
		}
		long id = requests.insert(name, phone, key, brand, model,
				Validation.optional(r.storage(), "storage", 20), grade,
				Validation.optional(r.imei(), "imei", 40),
				Validation.optional(r.description(), "description", 1000), asking);
		return get(id);
	}

	/** The limited view of a request that is safe to show the customer. */
	public SellRequestStatus customerView(SellRequest s) {
		return toStatus(s);
	}

	/** Customer checks progress. Needs both the reference number and the phone number used. */
	public SellRequestStatus lookup(SellRequestLookup l, String clientKey) {
		if (!rateLimiter.tryAcquire("sell-lookup:" + clientKey, MAX_LOOKUPS_PER_IP_PER_HOUR, Duration.ofHours(1))) {
			throw new TooManyRequestsException("Too many attempts. Please try again later.");
		}
		if (l == null || l.id() == null || l.phone() == null || l.phone().isBlank()) {
			throw new BadRequestException("Reference number and phone number are required");
		}
		SellRequest found = requests.findByIdAndPhoneKey(l.id(), Validation.phoneKey(l.phone()))
				.orElseThrow(() -> new NotFoundException("No request found for that reference and phone number"));
		return toStatus(found);
	}

	/** Customer withdraws their own request. */
	public SellRequestStatus cancelByCustomer(SellRequestLookup l, String clientKey) {
		SellRequestStatus current = lookup(l, clientKey);
		if (requests.cancel(current.id()) == 0) {
			throw new BadRequestException("This request can no longer be cancelled");
		}
		return toStatus(get(current.id()));
	}

	/* ---------- staff side ---------- */

	public List<SellRequest> list(String status) {
		String s = status == null || status.isBlank() ? null : status.trim().toUpperCase();
		if (s != null && !STATUSES.contains(s)) {
			throw new BadRequestException("status must be one of " + STATUSES);
		}
		return requests.findAll(s);
	}

	public SellRequest get(long id) {
		return requests.findById(id).orElseThrow(() -> new NotFoundException("Sell request", id));
	}

	public SellRequest makeOffer(long id, OfferRequest r) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		BigDecimal offer = Validation.positiveMoney(r.offerPrice(), "offerPrice");
		String note = Validation.optional(r.note(), "note", 500);
		get(id);
		if (requests.setOffer(id, offer, note) == 0) {
			throw new ConflictException("An offer can only be made on a pending or offered request");
		}
		return get(id);
	}

	public SellRequest reject(long id, OfferRequest r) {
		String note = r == null ? null : Validation.optional(r.note(), "note", 500);
		get(id);
		if (requests.reject(id, note) == 0) {
			throw new ConflictException("Only a pending or offered request can be rejected");
		}
		return get(id);
	}

	/**
	 * The customer accepted the offer and handed the phone over: list it for sale. The price the
	 * shop paid (the offer) becomes the cost price. Runs in one transaction so a request cannot
	 * produce two listings.
	 */
	@Transactional
	public UsedPhone purchase(long id, PurchaseRequest r) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		SellRequest s = get(id);
		if (!"OFFERED".equals(s.status()) || s.offerPrice() == null) {
			throw new ConflictException("Make an offer first. Only an offered request can be purchased");
		}
		UsedPhone listing = usedPhones.create(new UsedPhone(null, s.brand(), s.model(), s.storage(),
				r.color(), s.conditionGrade(), r.batteryHealth(), s.imei(), s.description(),
				r.listingPrice(), s.offerPrice(), null, null, null, null, null, null));
		if (requests.markPurchased(id, listing.id()) == 0) {
			// Another staff member got there first; the transaction rolls the listing back.
			throw new ConflictException("This request was already processed");
		}
		return listing;
	}

	private SellRequestStatus toStatus(SellRequest s) {
		return new SellRequestStatus(s.id(), s.brand(), s.model(), s.askingPrice(), s.offerPrice(), s.status());
	}
}
