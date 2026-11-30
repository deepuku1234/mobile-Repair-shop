package com.example.mobile_shop_repair.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.Invoice;
import com.example.mobile_shop_repair.model.InvoiceLine;
import com.example.mobile_shop_repair.model.JobPartRef;
import com.example.mobile_shop_repair.model.Part;
import com.example.mobile_shop_repair.model.Payment;
import com.example.mobile_shop_repair.model.RepairJob;
import com.example.mobile_shop_repair.repository.JobPartRepository;
import com.example.mobile_shop_repair.repository.PartRepository;
import com.example.mobile_shop_repair.repository.PaymentRepository;
import com.example.mobile_shop_repair.repository.RepairJobRepository;

/** Parts used on a job, invoice calculation and payments. */
@Service
public class BillingService {

	private static final Set<String> METHODS = Set.of("CASH", "CARD", "UPI", "OTHER");

	private final RepairJobRepository jobs;
	private final JobPartRepository jobParts;
	private final PartRepository parts;
	private final PaymentRepository payments;

	public BillingService(RepairJobRepository jobs, JobPartRepository jobParts,
			PartRepository parts, PaymentRepository payments) {
		this.jobs = jobs;
		this.jobParts = jobParts;
		this.parts = parts;
		this.payments = payments;
	}

	public Invoice invoice(long jobId) {
		RepairJob job = jobs.findById(jobId).orElseThrow(() -> new NotFoundException("Repair job", jobId));
		List<InvoiceLine> lines = jobParts.findLines(jobId);
		List<Payment> paid = payments.findByJob(jobId);
		BigDecimal partsTotal = lines.stream().map(InvoiceLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal labor = job.laborCharge() == null ? BigDecimal.ZERO : job.laborCharge();
		BigDecimal total = partsTotal.add(labor);
		BigDecimal paidTotal = paid.stream().map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
		return new Invoice(job.id(), job.customerName(), job.phone(),
				job.deviceBrand() + " " + job.deviceModel(), job.issue(), job.status(),
				labor, lines, partsTotal, total, paidTotal, total.subtract(paidTotal), paid);
	}

	@Transactional
	public Invoice addPart(long jobId, Long partId, Integer quantity) {
		jobs.findById(jobId).orElseThrow(() -> new NotFoundException("Repair job", jobId));
		if (partId == null || quantity == null) {
			throw new BadRequestException("partId and quantity are required");
		}
		if (quantity <= 0) {
			throw new BadRequestException("quantity must be positive");
		}
		Part part = parts.findById(partId).orElseThrow(() -> new NotFoundException("Part", partId));
		if (!parts.decrementStock(partId, quantity)) {
			throw new BadRequestException(
					"Not enough stock for " + part.name() + " (available: " + part.quantity() + ")");
		}
		jobParts.insert(jobId, partId, quantity, part.unitPrice());
		return invoice(jobId);
	}

	@Transactional
	public Invoice removePart(long jobId, long lineId) {
		JobPartRef ref = jobParts.findRef(lineId, jobId)
				.orElseThrow(() -> new NotFoundException("Part line", lineId));
		parts.incrementStock(ref.partId(), ref.quantity());
		jobParts.delete(lineId);
		return invoice(jobId);
	}

	@Transactional
	public Invoice pay(long jobId, BigDecimal amount, String method) {
		Invoice current = invoice(jobId);
		String normalizedMethod = method == null || method.isBlank() ? "CASH" : method.trim().toUpperCase();
		if (!METHODS.contains(normalizedMethod)) {
			throw new BadRequestException("method must be one of " + METHODS);
		}
		if (amount == null || amount.signum() <= 0) {
			throw new BadRequestException("amount must be greater than zero");
		}
		if (amount.compareTo(current.balance()) > 0) {
			throw new BadRequestException("amount exceeds the balance due (" + current.balance() + ")");
		}
		payments.insert(jobId, amount, normalizedMethod);
		return invoice(jobId);
	}
}
