package com.example.mobile_shop_repair.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record DashboardSummary(
		BigDecimal revenueToday,
		BigDecimal revenueMonth,
		long openJobs,
		long totalJobs,
		BigDecimal outstandingBalance,
		Map<String, Long> jobsByStatus,
		List<BrandCount> topBrands,
		List<Part> lowStock) {

	public record BrandCount(String brand, long count) {
	}
}
