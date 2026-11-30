package com.example.mobile_shop_repair.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.example.mobile_shop_repair.model.DashboardSummary;
import com.example.mobile_shop_repair.repository.DashboardRepository;
import com.example.mobile_shop_repair.repository.PartRepository;
import com.example.mobile_shop_repair.repository.PaymentRepository;

@Service
public class DashboardService {

	private final DashboardRepository dashboard;
	private final PaymentRepository payments;
	private final PartRepository parts;
	private final RepairJobService jobs;

	public DashboardService(DashboardRepository dashboard, PaymentRepository payments,
			PartRepository parts, RepairJobService jobs) {
		this.dashboard = dashboard;
		this.payments = payments;
		this.parts = parts;
		this.jobs = jobs;
	}

	public DashboardSummary summary() {
		LocalDate today = LocalDate.now();
		return new DashboardSummary(
				payments.totalSince(today.atStartOfDay()),
				payments.totalSince(today.withDayOfMonth(1).atStartOfDay()),
				dashboard.countOpenJobs(),
				dashboard.countJobs(),
				dashboard.outstandingBalance(),
				jobs.statusCounts(),
				dashboard.topBrands(5),
				parts.findLowStock());
	}
}
