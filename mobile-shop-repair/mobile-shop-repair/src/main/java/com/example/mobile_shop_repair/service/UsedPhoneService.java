package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.example.mobile_shop_repair.dto.EnquiryRequest;
import com.example.mobile_shop_repair.dto.SaleRequest;
import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.ConflictException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.exception.TooManyRequestsException;
import com.example.mobile_shop_repair.model.BuyEnquiry;
import com.example.mobile_shop_repair.model.PublicUsedPhone;
import com.example.mobile_shop_repair.model.UsedPhone;
import com.example.mobile_shop_repair.repository.BuyEnquiryRepository;
import com.example.mobile_shop_repair.repository.UsedPhonePhotoRepository;
import com.example.mobile_shop_repair.repository.UsedPhoneRepository;
import com.example.mobile_shop_repair.util.Validation;

/** Second-hand phones for sale, plus the enquiries customers send about them. */
@Service
public class UsedPhoneService {

	public static final Set<String> GRADES = Set.of("LIKE_NEW", "GOOD", "FAIR", "POOR");
	/** Statuses staff can set directly. SOLD is only reached through {@link #sell}. */
	public static final Set<String> SETTABLE_STATUSES = Set.of("AVAILABLE", "RESERVED", "HIDDEN");
	public static final Set<String> ENQUIRY_STATUSES = Set.of("NEW", "CONTACTED", "CLOSED");

	private static final int MAX_ENQUIRIES_PER_IP_PER_HOUR = 10;
	private static final int MAX_ENQUIRIES_PER_PHONE_PER_DAY = 5;

	private final UsedPhoneRepository phones;
	private final UsedPhonePhotoRepository photos;
	private final BuyEnquiryRepository enquiries;
	private final RateLimiter rateLimiter;

	public UsedPhoneService(UsedPhoneRepository phones, UsedPhonePhotoRepository photos,
			BuyEnquiryRepository enquiries, RateLimiter rateLimiter) {
		this.phones = phones;
		this.photos = photos;
		this.enquiries = enquiries;
		this.rateLimiter = rateLimiter;
	}

	/* ---------- public (customer) side ---------- */

	public List<PublicUsedPhone> catalogue(String brand, String q, BigDecimal maxPrice) {
		if (maxPrice != null && maxPrice.signum() < 0) {
			throw new BadRequestException("maxPrice cannot be negative");
		}
		List<PublicUsedPhone> found = phones.searchPublic(Validation.optional(brand, "brand", 50),
				Validation.optional(q, "search", 80), maxPrice);
		Map<Long, List<Long>> photoIds = photos.idsFor(found.stream().map(PublicUsedPhone::id).toList());
		return found.stream().map(p -> p.withPhotos(photoIds.getOrDefault(p.id(), List.of()))).toList();
	}

	public PublicUsedPhone publicGet(long id) {
		PublicUsedPhone p = phones.findPublicById(id).orElseThrow(() -> new NotFoundException("Phone", id));
		return p.withPhotos(photos.idsFor(id));
	}

	/** A customer says they want to buy a listed phone. Staff then contact them. */
	public BuyEnquiry enquire(long usedPhoneId, EnquiryRequest r, String clientKey) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		if (!rateLimiter.tryAcquire("enquiry:" + clientKey, MAX_ENQUIRIES_PER_IP_PER_HOUR, Duration.ofHours(1))) {
			throw new TooManyRequestsException("Too many requests. Please try again later.");
		}
		String name = Validation.required(r.name(), "name", 100);
		String phone = Validation.required(r.phone(), "phone", 30);
		String key = Validation.phoneKey(phone);
		String message = Validation.optional(r.message(), "message", 500);
		publicGet(usedPhoneId);
		if (enquiries.countRecentByPhone(key) >= MAX_ENQUIRIES_PER_PHONE_PER_DAY) {
			throw new TooManyRequestsException("This phone number has sent too many enquiries today.");
		}
		long id = enquiries.insert(usedPhoneId, name, phone, key, message);
		return enquiries.findById(id).orElseThrow(() -> new NotFoundException("Enquiry", id));
	}

	/* ---------- staff side ---------- */

	public List<UsedPhone> list(String status, String q) {
		String s = status == null || status.isBlank() ? null : status.trim().toUpperCase();
		if (s != null && !SETTABLE_STATUSES.contains(s) && !"SOLD".equals(s)) {
			throw new BadRequestException("status must be AVAILABLE, RESERVED, HIDDEN or SOLD");
		}
		return phones.search(s, Validation.optional(q, "search", 80));
	}

	public UsedPhone get(long id) {
		return phones.findById(id).orElseThrow(() -> new NotFoundException("Phone", id));
	}

	public UsedPhone create(UsedPhone request) {
		return get(phones.insert(normalize(request)));
	}

	public UsedPhone update(long id, UsedPhone request) {
		UsedPhone clean = normalize(request);
		get(id);
		if (phones.update(id, clean) == 0) {
			throw new ConflictException("A sold phone cannot be edited");
		}
		return get(id);
	}

	public UsedPhone updateStatus(long id, String status) {
		String s = status == null ? "" : status.trim().toUpperCase();
		if (!SETTABLE_STATUSES.contains(s)) {
			throw new BadRequestException("status must be one of " + SETTABLE_STATUSES
					+ ". Use the sell action to mark a phone as sold.");
		}
		get(id);
		if (phones.updateStatus(id, s) == 0) {
			throw new ConflictException("A sold phone cannot be changed");
		}
		return get(id);
	}

	public UsedPhone sell(long id, SaleRequest r) {
		if (r == null) {
			throw new BadRequestException("Request body is required");
		}
		BigDecimal price = Validation.positiveMoney(r.soldPrice(), "soldPrice");
		String buyer = Validation.required(r.buyerName(), "buyerName", 100);
		String buyerPhone = Validation.optional(r.buyerPhone(), "buyerPhone", 30);
		get(id);
		if (phones.markSold(id, price, buyer, buyerPhone) == 0) {
			throw new ConflictException("This phone has already been sold");
		}
		return get(id);
	}

	public void delete(long id) {
		if (phones.delete(id) == 0) {
			throw new NotFoundException("Phone", id);
		}
	}

	public List<BuyEnquiry> listEnquiries(String status) {
		String s = status == null || status.isBlank() ? null : status.trim().toUpperCase();
		if (s != null && !ENQUIRY_STATUSES.contains(s)) {
			throw new BadRequestException("status must be one of " + ENQUIRY_STATUSES);
		}
		return enquiries.findAll(s);
	}

	public BuyEnquiry updateEnquiryStatus(long id, String status) {
		String s = status == null ? "" : status.trim().toUpperCase();
		if (!ENQUIRY_STATUSES.contains(s)) {
			throw new BadRequestException("status must be one of " + ENQUIRY_STATUSES);
		}
		if (enquiries.updateStatus(id, s) == 0) {
			throw new NotFoundException("Enquiry", id);
		}
		return enquiries.findById(id).orElseThrow(() -> new NotFoundException("Enquiry", id));
	}

	/** Validates staff input and returns a clean copy that is safe to store. */
	UsedPhone normalize(UsedPhone b) {
		if (b == null) {
			throw new BadRequestException("Request body is required");
		}
		String grade = b.conditionGrade() == null ? "" : b.conditionGrade().trim().toUpperCase();
		if (!GRADES.contains(grade)) {
			throw new BadRequestException("conditionGrade must be one of " + GRADES);
		}
		if (b.batteryHealth() != null && (b.batteryHealth() < 0 || b.batteryHealth() > 100)) {
			throw new BadRequestException("batteryHealth must be between 0 and 100");
		}
		return new UsedPhone(null,
				Validation.required(b.brand(), "brand", 50),
				Validation.required(b.model(), "model", 80),
				Validation.optional(b.storage(), "storage", 20),
				Validation.optional(b.color(), "color", 30),
				grade, b.batteryHealth(),
				Validation.optional(b.imei(), "imei", 40),
				Validation.optional(b.description(), "description", 1000),
				Validation.positiveMoney(b.price(), "price"),
				Validation.money(b.costPrice(), "costPrice"),
				null, null, null, null, null, null);
	}
}
