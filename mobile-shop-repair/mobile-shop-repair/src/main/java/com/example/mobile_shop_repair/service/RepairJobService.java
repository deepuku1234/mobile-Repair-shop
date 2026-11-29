package com.example.mobile_shop_repair.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.mobile_shop_repair.exception.BadRequestException;
import com.example.mobile_shop_repair.exception.NotFoundException;
import com.example.mobile_shop_repair.model.JobPartRef;
import com.example.mobile_shop_repair.model.RepairJob;
import com.example.mobile_shop_repair.repository.JobPartRepository;
import com.example.mobile_shop_repair.repository.PartRepository;
import com.example.mobile_shop_repair.repository.RepairJobRepository;
import com.example.mobile_shop_repair.util.Validation;

@Service
public class RepairJobService {

	public static final Set<String> STATUSES =
			Set.of("RECEIVED", "DIAGNOSING", "IN_REPAIR", "READY", "DELIVERED", "CANCELLED");

	private final RepairJobRepository jobs;
	private final JobPartRepository jobParts;
	private final PartRepository parts;
	private final CustomerService customers;

	public RepairJobService(RepairJobRepository jobs, JobPartRepository jobParts,
			PartRepository parts, CustomerService customers) {
		this.jobs = jobs;
		this.jobParts = jobParts;
		this.parts = parts;
		this.customers = customers;
	}

	public List<RepairJob> list(String status, String search, Long customerId) {
		return jobs.findAll(status, search, customerId);
	}

	public RepairJob get(long id) {
		return jobs.findById(id).orElseThrow(() -> new NotFoundException("Repair job", id));
	}

	@Transactional
	public RepairJob create(RepairJob request) {
		RepairJob job = normalize(request);
		long customerId = customers.findOrCreate(job.customerName(), job.phone());
		return get(jobs.insert(job.withCustomerId(customerId)));
	}

	@Transactional
	public RepairJob update(long id, RepairJob request) {
		RepairJob job = normalize(request);
		long customerId = customers.findOrCreate(job.customerName(), job.phone());
		if (jobs.update(id, job.withCustomerId(customerId)) == 0) {
			throw new NotFoundException("Repair job", id);
		}
		return get(id);
	}

	public RepairJob updateStatus(long id, String status) {
		String normalized = status == null ? "" : status.trim().toUpperCase();
		if (!STATUSES.contains(normalized)) {
			throw new BadRequestException("status must be one of " + STATUSES);
		}
		if (jobs.updateStatus(id, normalized) == 0) {
			throw new NotFoundException("Repair job", id);
		}
		return get(id);
	}

	/** Deletes a job and returns any parts used on it back to stock. */
	@Transactional
	public void delete(long id) {
		get(id);
		for (JobPartRef ref : jobParts.findRefsByJob(id)) {
			parts.incrementStock(ref.partId(), ref.quantity());
		}
		jobs.delete(id);
	}

	/** Number of jobs per status, including statuses with zero jobs. */
	public Map<String, Long> statusCounts() {
		Map<String, Long> out = new LinkedHashMap<>();
		STATUSES.stream().sorted().forEach(s -> out.put(s, 0L));
		jobs.countByStatus().forEach((status, count) -> out.merge(status, count, Long::sum));
		return out;
	}

	private RepairJob normalize(RepairJob b) {
		if (b == null) {
			throw new BadRequestException("Request body is required");
		}
		String status = b.status() == null || b.status().isBlank()
				? "RECEIVED" : b.status().trim().toUpperCase();
		if (!STATUSES.contains(status)) {
			throw new BadRequestException("status must be one of " + STATUSES);
		}
		return new RepairJob(null, null,
				Validation.required(b.customerName(), "customerName", 100),
				Validation.required(b.phone(), "phone", 30),
				Validation.required(b.deviceBrand(), "deviceBrand", 50),
				Validation.required(b.deviceModel(), "deviceModel", 80),
				Validation.optional(b.imei(), "imei", 40),
				Validation.required(b.issue(), "issue", 500),
				status,
				Validation.optional(b.assignedTo(), "assignedTo", 50),
				Validation.money(b.estimatedCost(), "estimatedCost"),
				Validation.money(b.laborCharge(), "laborCharge"),
				null);
	}
}
